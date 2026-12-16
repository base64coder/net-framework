/**
 * net_checks / net_hook 自测套件：
 *   node --test .agents/hooks/tests/test_net_checks.mjs
 */

import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import test, { describe } from "node:test";
import { fileURLToPath } from "node:url";
import * as c from "../net_checks.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const HOOKS = path.resolve(__dirname, "..");
const REPO = path.resolve(HOOKS, "..", "..");
const FIX = path.join(__dirname, "fixtures");

function fixture(name) {
  return fs.readFileSync(path.join(FIX, name), "utf8");
}

function rules(findings, level = null) {
  return findings.filter((f) => level === null || f.level === level).map((f) => f.rule);
}

function errorsIn(filePath) {
  return c
    .checkFile(filePath, fs.readFileSync(filePath, "utf8"))
    .filter((f) => f.level === c.ERROR)
    .map((f) => f.render(filePath));
}

function walkFiles(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === "target" || entry.name === ".git" || entry.name === ".agents") continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      walkFiles(full, out);
    } else if (/\.(java|xml)$/i.test(entry.name)) {
      out.push(full);
    }
  }
  return out;
}

describe("NetFrameworkViolationsAreCaught", () => {
  test("catches legacy javax.inject and javax.annotation imports", () => {
    const f = c.checkJava(
      "core/src/main/java/com/dtc/core/bootstrap/ioc/BadLegacyJavaxBean.java",
      fixture("JavaxLegacyImport.java.fixture")
    );
    assert.equal(rules(f, c.ERROR).filter((r) => r === "JAVAX_LEGACY_IMPORT").length, 2);
  });

  test("catches Spring and MyBatis-Plus imports", () => {
    const f = c.checkJava(
      "core/src/main/java/com/dtc/core/BadSpringService.java",
      "import org.springframework.stereotype.Service;\nimport com.baomidou.mybatisplus.annotation.TableName;\n"
    );
    assert.equal(rules(f, c.ERROR).filter((r) => r === "FORBIDDEN_SPRING_OR_ORM").length, 2);
  });

  test("catches Guice AOP bindInterceptor and aopalliance in main sources", () => {
    const f = c.checkJava(
      "core/src/main/java/com/dtc/core/bootstrap/ioc/BadGuiceAopModule.java",
      fixture("GuiceAopModule.java.fixture")
    );
    assert.equal(rules(f, c.ERROR).filter((r) => r === "GUICE_AOP_INTERCEPTOR").length, 2);
  });

  test("warns on Thread.sleep inside Netty ChannelHandler", () => {
    const f = c.checkJava(
      "core/src/main/java/com/dtc/core/network/tcp/BadBlockingHandler.java",
      fixture("BlockingChannelHandler.java.fixture")
    );
    assert.ok(rules(f, c.WARN).includes("NETTY_EVENTLOOP_SLEEP"));
  });

  test("warns on secondary getInt(0) inside TcpMessageHandler", () => {
    const f = c.checkJava(
      "core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.java",
      "public class TcpMessageHandler {\n  void handle(ByteBuf buf) { int len = buf.getInt(0); }\n}\n"
    );
    assert.ok(rules(f, c.WARN).includes("TCP_DOUBLE_LENGTH_READ"));
  });

  test("catches reverse module dependency in core/pom.xml and net-gateway/pom.xml", () => {
    const f = c.checkPomXml("core/pom.xml", fixture("CoreReverseDep.pom.xml.fixture"));
    assert.ok(rules(f, c.ERROR).includes("REVERSE_MODULE_DEPENDENCY"));

    const gwPom = c.checkPomXml(
      "framework/net-gateway/pom.xml",
      "<dependencies><dependency><groupId>com.dtc</groupId><artifactId>tcp-extension</artifactId></dependency><dependency><groupId>com.dtc</groupId><artifactId>samples</artifactId></dependency></dependencies>"
    );
    assert.equal(rules(gwPom, c.ERROR).filter((r) => r === "REVERSE_MODULE_DEPENDENCY").length, 2);

    const extPom = c.checkPomXml(
      "extensions/tcp-extension/pom.xml",
      "<dependencies><dependency><groupId>com.dtc</groupId><artifactId>samples</artifactId></dependency></dependencies>"
    );
    assert.ok(rules(extPom, c.ERROR).includes("REVERSE_MODULE_DEPENDENCY"));

    const gwJava = c.checkJava(
      "framework/net-gateway/src/main/java/com/dtc/gateway/BadGatewayDep.java",
      "import com.dtc.tcp.TcpExtension;\nimport com.dtc.samples.DemoHandler;\n"
    );
    assert.equal(rules(gwJava, c.ERROR).filter((r) => r === "REVERSE_MODULE_DEPENDENCY").length, 2);
  });

  test("catches legacy extension.xml creation", () => {
    const f = c.checkFile("extensions/tcp-extension/extension.xml", "<extension/>");
    assert.ok(rules(f, c.ERROR).includes("LEGACY_EXTENSION_XML"));
  });
});

describe("WholeNetFrameworkRepoHasZeroErrors", () => {
  test("scan core, framework, extensions, and samples", () => {
    const files = [
      path.join(REPO, "pom.xml"),
      ...walkFiles(path.join(REPO, "core")),
      ...walkFiles(path.join(REPO, "framework")),
      ...walkFiles(path.join(REPO, "extensions")),
      ...walkFiles(path.join(REPO, "samples")),
    ];
    assert.ok(files.length > 200, `Expected >200 source/pom files, got ${files.length}`);
    const bad = files.flatMap((f) => errorsIn(f));
    assert.deepEqual(bad, [], bad.join("\n"));
  });
});

describe("GuardRulesAndEdges", () => {
  test("jakarta imports and commented-out bindInterceptor pass cleanly", () => {
    const cleanJava =
      "import jakarta.inject.Inject;\nimport jakarta.annotation.PostConstruct;\n" +
      "// 已移除 bindInterceptor(Matchers.any(), ...)\npublic class CleanBean {}\n";
    assert.deepEqual(c.checkJava("core/src/main/java/CleanBean.java", cleanJava), []);
  });

  test("extensions pom depending on other modules is allowed", () => {
    assert.deepEqual(
      c.checkPomXml(
        "extensions/pom.xml",
        "<modules><module>mqtt-extension</module></modules><artifactId>core</artifactId>"
      ),
      []
    );
  });

  test("bash command decisions match workflow safety rules", () => {
    assert.equal(c.bashDecision("git commit --no-verify -m test")[0], "deny");
    assert.equal(c.bashDecision("mvn clean deploy")[0], "ask");
    assert.equal(c.bashDecision("mvn clean install -DskipTests")[0], "ask");
    assert.equal(
      c.bashDecision('mvn install "-Dmaven.repo.local=C:\\Temp\\m2-wp1" -DskipTests'),
      null
    );
    assert.equal(c.bashDecision("git push origin game-gateway")[0], "ask");
    assert.equal(c.bashDecision("git push --force origin game-gateway")[0], "ask");
    assert.equal(c.bashDecision("git reset --hard HEAD")[0], "ask");
    assert.equal(c.bashDecision("$env:TMP='C:\\Temp'; mvn -pl core -am test"), null);
    assert.equal(c.bashDecision("mvn clean verify"), null);
  });
});

describe("HookEndToEnd (Antigravity Contract)", () => {
  function runHook(mode, payload) {
    const r = spawnSync(process.execPath, [path.join(HOOKS, "net_hook.mjs"), mode], {
      input: typeof payload === "string" ? payload : JSON.stringify(payload),
      encoding: "utf8",
      timeout: 15000,
    });
    assert.equal(r.status, 0, r.stderr);
    return r.stdout.trim() ? JSON.parse(r.stdout) : {};
  }

  test("pre-command denies --no-verify, asks on unisolated install/deploy, allows verify", () => {
    const outDeny = runHook("pre-command", {
      toolCall: { name: "run_command", args: { CommandLine: "git commit --no-verify" } },
    });
    assert.equal(outDeny.decision, "deny");

    const outAsk = runHook("pre-command", {
      toolCall: { name: "run_command", args: { CommandLine: "mvn deploy" } },
    });
    assert.equal(outAsk.decision, "ask");

    const outAllow = runHook("pre-command", {
      toolCall: { name: "run_command", args: { CommandLine: "mvn clean verify" } },
    });
    assert.equal(outAllow.decision, "allow");
  });

  test("pre-edit asks on git-tracked .proto contract", () => {
    const p = path.join(REPO, "core/src/main/proto/network_message.proto");
    const out = runHook("pre-edit", {
      toolCall: { name: "edit_file", args: { Path: p, Target: "syntax", Replacement: "syntax" } },
    });
    assert.equal(out.decision, "ask");
  });

  test("pre-edit denies ERROR-level javax.inject import before writing", () => {
    const target = path.join(os.tmpdir(), "BadBean.java");
    const out = runHook("pre-edit", {
      toolCall: {
        name: "write_file",
        args: {
          Path: target,
          Content: fixture("JavaxLegacyImport.java.fixture"),
        },
      },
    });
    assert.equal(out.decision, "deny");
    assert.ok(out.reason.includes("JAVAX_LEGACY_IMPORT"));
  });

  test("post-edit + pre-invocation queues WARN once and clears queue", () => {
    const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "net-hook-test-"));
    const javaFile = path.join(tmpDir, "BadBlockingHandler.java");
    fs.writeFileSync(javaFile, fixture("BlockingChannelHandler.java.fixture"), "utf8");
    const convId = "test-conv-" + Date.now();
    try {
      const postOut = runHook("post-edit", {
        conversationId: convId,
        artifactDirectoryPath: tmpDir,
        toolCall: { name: "write_file", args: { Path: javaFile } },
      });
      assert.deepEqual(postOut, {});

      const preInv1 = runHook("pre-invocation", {
        conversationId: convId,
        artifactDirectoryPath: tmpDir,
      });
      assert.equal(preInv1.injectSteps?.length, 1);
      assert.ok(preInv1.injectSteps[0].systemMessage.systemMessage.includes("NETTY_EVENTLOOP_SLEEP"));

      const preInv2 = runHook("pre-invocation", {
        conversationId: convId,
        artifactDirectoryPath: tmpDir,
      });
      assert.deepEqual(preInv2, {});
    } finally {
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  });

  test("garbage input fails open and never crashes", () => {
    assert.deepEqual(runHook("pre-command", "not json"), { decision: "allow" });
    assert.deepEqual(runHook("post-edit", "not json"), {});
  });
});
