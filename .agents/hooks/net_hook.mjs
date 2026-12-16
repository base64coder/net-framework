/**
 * Antigravity 生命周期钩子入口（net-framework）：
 *   node ./hooks/net_hook.mjs <pre-command | pre-edit | post-edit | pre-invocation>
 *
 * 按 Antigravity hooks.json 契约（camelCase stdin/stdout）：
 * - pre-command（PreToolUse -> run_command）：按 bashDecision 返回 allow / ask / deny
 * - pre-edit（PreToolUse -> 文件写/改工具）：先对将写入的结果做静态检查，含 ERROR 直接 deny 退回修正；
 *   受保护文件或已入库 .proto 契约文件返回 ask；其余返回 allow
 * - post-edit（PostToolUse -> 文件写/改工具）：落盘后检查 WARN 级提示，写入会话待发队列并返回 {}
 * - pre-invocation（PreInvocation）：若会话待发队列有 WARN 提示则一次性注入 systemMessage 并清空队列
 *
 * 任何内部异常一律 fail-open（PreToolUse 返回 {"decision":"allow"}，其余返回 {}），绝不卡死工作流。
 */

import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import {
  ERROR,
  bashDecision,
  checkFile,
  isProtoContract,
  protectedReason,
} from "./net_checks.mjs";

function emit(obj) {
  process.stdout.write(JSON.stringify(obj));
}

function trackedByGit(filePath) {
  try {
    execFileSync("git", ["ls-files", "--error-unmatch", filePath], {
      cwd: path.dirname(filePath),
      stdio: "ignore",
      timeout: 5000,
    });
    return true;
  } catch {
    return false;
  }
}

function extractFilePath(args) {
  return args.Path || args.TargetFile || args.file_path || "";
}

/**
 * 模拟写入/替换后的文件内容，使 PreToolUse 能在落盘前直接拦截 ERROR 级缺陷。
 */
function simulateContent(toolName, args, filePath) {
  if (toolName === "write_file") {
    const content = typeof args.Content === "string" ? args.Content : null;
    if (content === null) return null;
    if (args.Append && filePath && fs.existsSync(filePath)) {
      try {
        return fs.readFileSync(filePath, "utf8") + content;
      } catch {
        return content;
      }
    }
    return content;
  }
  if (toolName === "write_to_file") {
    return typeof args.CodeContent === "string" ? args.CodeContent : null;
  }
  if (!filePath || !fs.existsSync(filePath)) return null;
  let existing;
  try {
    existing = fs.readFileSync(filePath, "utf8");
  } catch {
    return null;
  }
  if (toolName === "edit_file") {
    if (typeof args.Target !== "string" || !args.Target || !existing.includes(args.Target)) {
      return null;
    }
    return existing.split(args.Target).join(args.Replacement ?? "");
  }
  if (toolName === "replace_file_content") {
    if (
      typeof args.TargetContent !== "string" ||
      !args.TargetContent ||
      !existing.includes(args.TargetContent)
    ) {
      return null;
    }
    return existing.split(args.TargetContent).join(args.ReplacementContent ?? "");
  }
  if (toolName === "multi_replace_file_content" && Array.isArray(args.ReplacementChunks)) {
    let next = existing;
    for (const chunk of args.ReplacementChunks) {
      if (chunk && typeof chunk.TargetContent === "string" && chunk.TargetContent) {
        next = next.split(chunk.TargetContent).join(chunk.ReplacementContent ?? "");
      }
    }
    return next;
  }
  return null;
}

function pendingQueueFile(data) {
  const convId = String(data?.conversationId || "default").replace(/[^a-zA-Z0-9_-]/g, "_");
  if (data?.artifactDirectoryPath && typeof data.artifactDirectoryPath === "string") {
    const dir = path.join(data.artifactDirectoryPath, "scratch");
    return path.join(dir, `.net_hook_warnings_${convId}.json`);
  }
  return path.join(os.tmpdir(), `net_hook_warnings_${convId}.json`);
}

function preCommand(data) {
  const args = data?.toolCall?.args || {};
  const command = args.CommandLine || args.command || "";
  const verdict = bashDecision(command);
  if (verdict) {
    emit({ decision: verdict[0], reason: verdict[1] });
    return;
  }
  emit({ decision: "allow" });
}

function preEdit(data) {
  const toolName = data?.toolCall?.name || "";
  const args = data?.toolCall?.args || {};
  const filePath = extractFilePath(args);
  if (!filePath) {
    emit({ decision: "allow" });
    return;
  }

  const simulated = simulateContent(toolName, args, filePath);
  if (simulated !== null) {
    const findings = checkFile(filePath, simulated);
    if (findings.some((f) => f.level === ERROR)) {
      const rendered = findings.map((f) => f.render(filePath)).join("\n");
      emit({
        decision: "deny",
        reason:
          "net-framework 规范检查（GEMINI.md / .agents/rules/code-review.md）发现阻断问题，请修正后再写入：\n" +
          rendered,
      });
      return;
    }
  }

  const reason = protectedReason(filePath);
  if (reason) {
    emit({ decision: "ask", reason });
    return;
  }

  if (isProtoContract(filePath) && fs.existsSync(filePath) && trackedByGit(filePath)) {
    emit({
      decision: "ask",
      reason:
        "正在修改已入库的 Protobuf 线缆契约文件：请确认未复用已删字段编号、保持向后兼容，修改后需带 clean 重新编译生成存根",
    });
    return;
  }

  emit({ decision: "allow" });
}

function postEdit(data) {
  if (data?.error) {
    emit({});
    return;
  }
  const args = data?.toolCall?.args || {};
  const filePath = extractFilePath(args);
  if (!filePath || !fs.existsSync(filePath)) {
    emit({});
    return;
  }
  let stat;
  try {
    stat = fs.statSync(filePath);
  } catch {
    emit({});
    return;
  }
  if (!stat.isFile()) {
    emit({});
    return;
  }
  let text;
  try {
    text = fs.readFileSync(filePath, "utf8");
  } catch {
    emit({});
    return;
  }
  const findings = checkFile(filePath, text);
  if (findings.length > 0) {
    const queuePath = pendingQueueFile(data);
    try {
      fs.mkdirSync(path.dirname(queuePath), { recursive: true });
      let existing = [];
      if (fs.existsSync(queuePath)) {
        existing = JSON.parse(fs.readFileSync(queuePath, "utf8"));
        if (!Array.isArray(existing)) existing = [];
      }
      const merged = [...new Set([...existing, ...findings.map((f) => f.render(filePath))])];
      fs.writeFileSync(queuePath, JSON.stringify(merged), "utf8");
    } catch {
      // 忽略队列写入异常，绝不影响主流程
    }
  }
  emit({});
}

function preInvocation(data) {
  const queuePath = pendingQueueFile(data);
  if (!fs.existsSync(queuePath)) {
    emit({});
    return;
  }
  try {
    const items = JSON.parse(fs.readFileSync(queuePath, "utf8"));
    fs.unlinkSync(queuePath);
    if (Array.isArray(items) && items.length > 0) {
      emit({
        injectSteps: [
          {
            systemMessage: {
              systemMessage:
                "net-framework 规范检查提示（.agents/rules/code-review.md）：\n" + items.join("\n"),
              metadata: { source: "net-framework-guards" },
            },
          },
        ],
      });
      return;
    }
  } catch {
    try {
      if (fs.existsSync(queuePath)) fs.unlinkSync(queuePath);
    } catch {
      // ignore
    }
  }
  emit({});
}

function main() {
  const mode = process.argv[2] || "";
  const isPreTool = mode === "pre-command" || mode === "pre-edit";
  const fallback = isPreTool ? { decision: "allow" } : {};

  if (process.env.NET_HOOKS_DISABLED === "1" || process.env.DTC_HOOKS_DISABLED === "1") {
    emit(fallback);
    return;
  }

  let raw = "";
  try {
    raw = fs.readFileSync(0, "utf8");
  } catch {
    emit(fallback);
    return;
  }

  let data;
  try {
    data = JSON.parse(raw);
  } catch {
    emit(fallback);
    return;
  }

  try {
    if (mode === "pre-command") return preCommand(data);
    if (mode === "pre-edit") return preEdit(data);
    if (mode === "post-edit") return postEdit(data);
    if (mode === "pre-invocation") return preInvocation(data);
    emit(fallback);
  } catch {
    emit(fallback);
  }
}

main();
