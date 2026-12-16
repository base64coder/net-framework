/**
 * net-framework 静态检查与守卫规则。
 *
 * 每一条规则均对应 GEMINI.md §2 硬约束与 .agents/rules/code-review.md 中的真实架构边界与历史缺陷：
 * 1. JAVAX_LEGACY_IMPORT (ERROR)：禁止引入 javax.inject.* / javax.annotation.*（统一使用 jakarta.*）
 * 2. FORBIDDEN_SPRING_OR_ORM (ERROR)：禁止引入 Spring / MyBatis-Plus（网关基座不内置 Web/ORM 栈）
 * 3. GUICE_AOP_INTERCEPTOR (ERROR)：禁止在主源码中使用 Guice bindInterceptor / aopalliance（零代理热路径）
 * 4. NETTY_EVENTLOOP_SLEEP (WARN)：Netty ChannelHandler / Decoder 内调用 Thread.sleep 阻塞 IO 线程风险
 * 5. TCP_DOUBLE_LENGTH_READ (WARN)：TcpMessageHandler 内二次 getInt(0) 拆长度（Pipeline 已由 LengthFieldBasedFrameDecoder 剥离）
 * 6. REVERSE_MODULE_DEPENDENCY (ERROR)：core / net-api / net-annotations / net-gateway / net-cluster 反向依赖 extensions/* 或 samples，或 extensions/* 反向依赖 samples
 * 7. PROTO_LEGACY_GENERATED (ERROR)：pom.xml 将 protobuf 插件设为 @generated=true 重新引入 javax.annotation
 * 8. LEGACY_EXTENSION_XML (ERROR)：extensions/* 下新建或写入已废弃的 extension.xml（统一使用 extension.yml）
 *
 * 纯函数、零外部依赖，供 .agents/hooks/net_hook.mjs 与 tests/test_net_checks.mjs 共用。
 */

export const ERROR = "ERROR";
export const WARN = "WARN";

export class Finding {
  /**
   * @param {"ERROR" | "WARN"} level
   * @param {string} rule
   * @param {number} line
   * @param {string} message
   */
  constructor(level, rule, line, message) {
    this.level = level;
    this.rule = rule;
    this.line = line;
    this.message = message;
    Object.freeze(this);
  }

  render(filePath) {
    return `[${this.level}] ${this.rule} ${filePath}:${this.line} ${this.message}`;
  }
}

function lineOf(text, index) {
  let count = 1;
  const end = Math.min(index, text.length);
  for (let i = 0; i < end; i++) {
    if (text.charCodeAt(i) === 10) count++;
  }
  return count;
}

function inComment(text, index) {
  const lineStart = text.lastIndexOf("\n", index - 1) + 1;
  const head = text.slice(lineStart, index);
  const stripped = head.trimStart();
  return head.includes("//") || stripped.startsWith("*") || stripped.startsWith("/*");
}

// ---------------------------------------------------------------- Java 源码检查

const NETTY_IO_HANDLER_RE =
  /\b(?:extends|implements)\s+[^{]*\b(?:SimpleChannelInboundHandler|ChannelInboundHandlerAdapter|ChannelDuplexHandler|ChannelOutboundHandlerAdapter|ByteToMessageDecoder|MessageToByteEncoder|ReplayingDecoder)\b/;

export function checkJava(filePath, text) {
  const out = [];
  const norm = "/" + filePath.replace(/\\/g, "/").replace(/^\/+/, "");
  const isTest = norm.includes("/src/test/");
  const isGenerated = norm.includes("/target/generated-sources/");
  if (isGenerated) return out;

  // 1. 禁止混入 javax.inject.* / javax.annotation.*（GEMINI.md §2：统一 jakarta.*）
  for (const m of text.matchAll(/^\s*import\s+(javax\.(?:inject|annotation)\.[A-Za-z0-9_.*]+)\s*;/gm)) {
    out.push(
      new Finding(
        ERROR,
        "JAVAX_LEGACY_IMPORT",
        lineOf(text, m.index),
        `引入了 ${m[1]}：本仓已移除 javax.annotation-api / javax.inject，请统一使用 jakarta.inject.* 或 jakarta.annotation.*`
      )
    );
  }

  // 2. 禁止引入 Spring / MyBatis-Plus 等重框架（GEMINI.md §2：长连接网关职责边界）
  for (const m of text.matchAll(
    /^\s*import\s+((?:org\.springframework|com\.baomidou\.mybatisplus)\.[A-Za-z0-9_.*]+)\s*;/gm
  )) {
    out.push(
      new Finding(
        ERROR,
        "FORBIDDEN_SPRING_OR_ORM",
        lineOf(text, m.index),
        `引入了 ${m[1]}：net-framework 为纯 Guice + Netty 长连接网关基座，严禁引入 Spring 或业务 ORM 框架`
      )
    );
  }

  // 3. 禁止回潮 Guice AOP / aopalliance 切面（fa87ffb：零代理热路径）
  if (!isTest) {
    for (const m of text.matchAll(/^\s*import\s+(org\.aopalliance\.[A-Za-z0-9_.*]+)\s*;/gm)) {
      out.push(
        new Finding(
          ERROR,
          "GUICE_AOP_INTERCEPTOR",
          lineOf(text, m.index),
          `引入了 ${m[1]}：本仓已移除 Guice AOP 切面（热路径零代理），请在协议 Handler 内显式调用 ResponseEnvelopeSupport / NetworkMessageExceptionSupport`
        )
      );
    }
    for (const m of text.matchAll(/\bbindInterceptor\s*\(/g)) {
      if (inComment(text, m.index)) continue;
      out.push(
        new Finding(
          ERROR,
          "GUICE_AOP_INTERCEPTOR",
          lineOf(text, m.index),
          "调用 bindInterceptor(...)：本仓严禁使用 Guice AOP 动态代理拦截器，请改用显式调用链"
        )
      );
    }
  }

  // 4. Netty IO Handler / Decoder 内调用 Thread.sleep 阻塞 EventLoop 告警
  if (!isTest && NETTY_IO_HANDLER_RE.test(text)) {
    for (const m of text.matchAll(/\bThread\.sleep\s*\(/g)) {
      if (inComment(text, m.index)) continue;
      out.push(
        new Finding(
          WARN,
          "NETTY_EVENTLOOP_SLEEP",
          lineOf(text, m.index),
          "Netty ChannelHandler / Decoder 中出现 Thread.sleep(...)：会阻塞 EventLoop IO 线程导致同线程所有长连接卡顿，请改用 ctx.executor().schedule(...) 或投递至 Disruptor 业务队列"
        )
      );
    }
  }

  // 5. TcpMessageHandler 内二次拆 4B 长度头告警（002ad3d）
  if (!isTest && norm.endsWith("/TcpMessageHandler.java")) {
    for (const m of text.matchAll(/\.\bgetInt\s*\(\s*0\s*\)/g)) {
      if (inComment(text, m.index)) continue;
      out.push(
        new Finding(
          WARN,
          "TCP_DOUBLE_LENGTH_READ",
          lineOf(text, m.index),
          "TcpMessageHandler 中调用 getInt(0)：TCP Pipeline 已由 LengthFieldBasedFrameDecoder 剥离 4 字节长度头，应用层请直接按 TcpFraming [1B 类型][N B 数据] 解析"
        )
      );
    }
  }

  // 6. 底层核心/框架模块 Java 源码禁止反向 import extensions/* 或 samples 包（GEMINI.md §2：单向依赖）
  if (
    !isTest &&
    /\/(?:core|framework\/(?:net-api|net-annotations|net-gateway|net-cluster(?:\/[^/]+)?))\/src\/main\/java\//i.test(
      norm
    )
  ) {
    for (const m of text.matchAll(
      /^\s*import\s+(com\.dtc\.(?:tcp|ws|mqtt|udp|custom|samples)\.[A-Za-z0-9_.*]+)\s*;/gm
    )) {
      out.push(
        new Finding(
          ERROR,
          "REVERSE_MODULE_DEPENDENCY",
          lineOf(text, m.index),
          `底层模块源码反向引入 ${m[1]}：core / framework/* 严禁反向依赖 extensions/* 或 samples`
        )
      );
    }
  }

  return out;
}

// ---------------------------------------------------------------- Maven POM 与扩展配置检查

const LOWER_LAYER_POM_RE =
  /(?:^|\/)(?:core|framework\/(?:net-api|net-annotations|net-gateway|net-cluster(?:\/[^/]+)?))\/pom\.xml$/i;
const EXTENSION_POM_RE = /(?:^|\/)extensions\/(?:[^/]+\/)?pom\.xml$/i;

export function checkPomXml(filePath, text) {
  const out = [];
  const norm = filePath.replace(/\\/g, "/");

  if (LOWER_LAYER_POM_RE.test(norm)) {
    for (const m of text.matchAll(
      /<artifactId>\s*((?:tcp|mqtt|websocket|udp|custom)-extension|samples(?:-[a-z0-9-]+)?|net-samples)\s*<\/artifactId>/gi
    )) {
      out.push(
        new Finding(
          ERROR,
          "REVERSE_MODULE_DEPENDENCY",
          lineOf(text, m.index),
          `底层模块反向依赖 ${m[1]}：违反单向分层约束（core / framework/* 严禁依赖 extensions/* 或 samples）`
        )
      );
    }
  } else if (EXTENSION_POM_RE.test(norm)) {
    for (const m of text.matchAll(
      /<artifactId>\s*(samples(?:-[a-z0-9-]+)?|net-samples)\s*<\/artifactId>/gi
    )) {
      out.push(
        new Finding(
          ERROR,
          "REVERSE_MODULE_DEPENDENCY",
          lineOf(text, m.index),
          `生产扩展模块反向依赖 ${m[1]}：extensions/* 严禁反向依赖 samples 示例模块`
        )
      );
    }
  }

  for (const m of text.matchAll(/@generated\s*=\s*true\b/gi)) {
    out.push(
      new Finding(
        ERROR,
        "PROTO_LEGACY_GENERATED",
        lineOf(text, m.index),
        "protobuf-maven-plugin 配置为 @generated=true 会生成 javax.annotation.Generated 导致编译缺失，请保持 @generated=omit"
      )
    );
  }

  return out;
}

export function checkExtensionXml(filePath) {
  const norm = filePath.replace(/\\/g, "/");
  if (/(?:^|\/)extensions\/[^/]+\/(?:.*\/)?extension\.xml$/i.test(norm)) {
    return [
      new Finding(
        ERROR,
        "LEGACY_EXTENSION_XML",
        1,
        "扩展描述文件已统一为 extension.yml / extension.yaml（03a5029），禁止新建或使用 extension.xml"
      ),
    ];
  }
  return [];
}

export function checkFile(filePath, text) {
  const lower = filePath.toLowerCase();
  const norm = filePath.replace(/\\/g, "/").toLowerCase();
  if (norm.endsWith("/extension.xml") || lower === "extension.xml") {
    return checkExtensionXml(filePath);
  }
  if (lower.endsWith(".java")) return checkJava(filePath, text);
  if (norm.endsWith("/pom.xml") || lower === "pom.xml") return checkPomXml(filePath, text);
  return [];
}

// ---------------------------------------------------------------- 写前与命令执行守卫

export function isProtoContract(filePath) {
  const norm = filePath.replace(/\\/g, "/");
  return norm.includes("/src/main/proto/") && norm.toLowerCase().endsWith(".proto");
}

const PROTECTED = [
  [
    /(?:^|\/)net-framework\/pom\.xml$|^pom\.xml$/i,
    "正在修改根聚合 pom.xml：请确认未破坏依赖版本矩阵或内网 Nexus distributionManagement，且未在核心模块引入重型 Web/ORM 框架",
  ],
];

export function protectedReason(filePath) {
  const norm = filePath.replace(/\\/g, "/");
  for (const [pattern, reason] of PROTECTED) {
    if (pattern.test(norm)) return reason;
  }
  return null;
}

/**
 * @param {string} command
 * @returns {["deny" | "ask", string] | null}
 */
export function bashDecision(command) {
  const c = command || "";
  if (/--no-verify\b|-c\s+commit\.gpgsign=false|--no-gpg-sign\b/.test(c)) {
    return ["deny", "禁止跳过 git 钩子或签名（--no-verify 等）：钩子报错请先修复根因"];
  }
  if (/\bmvn(?:\.cmd)?\b[^\n;|&]*\bdeploy\b/i.test(c)) {
    return [
      "ask",
      "mvn deploy 会将构件发布至内网 Nexus 私服（11.0.0.122:8894）：请确认需求方已明确指示发布（GEMINI.md §2）",
    ];
  }
  if (
    /\bmvn(?:\.cmd)?\b[^\n;|&]*\binstall\b/i.test(c) &&
    !/maven\.repo\.local\s*=/.test(c)
  ) {
    return [
      "ask",
      "不带 -Dmaven.repo.local 的 mvn install 会写入共享本地仓库 D:\\dev\\.m2\\repository：请确认已由主管统一协调、不会污染并行工作包（.agents/rules/workflow.md §2）",
    ];
  }
  if (/\bgit\s+push\b/.test(c)) {
    if (/--force\b|--force-with-lease\b|\s-f\b/.test(c)) {
      return ["ask", "强推会改写远端分支历史，请需求方确认后再执行"];
    }
    return ["ask", "推送是对外动作：仅在需求方明确指示「推送」后执行（.agents/rules/workflow.md §2）"];
  }
  if (/\bgit\s+(reset\s+--hard|clean\s+-[a-z]*f|checkout\s+--\s|restore\s+\.)/.test(c)) {
    return ["ask", "该命令会丢弃工作区未提交改动，请需求方确认后再执行"];
  }
  return null;
}
