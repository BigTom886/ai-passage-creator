// Claude Code -> LiteLLM 修复代理
// 作用：
//   1. 记录 Claude Code 的真实请求体（便于定位问题）
//   2. 修复消息结构：把位于对话中间的 system 消息降级为 user，
//      合并开头的连续 system 消息，绕过后端 chat template 的严格校验
//   3. 原样转发到上游 LiteLLM，流式响应透传
const http = require("http");
const fs = require("fs");
const path = require("path");

const UPSTREAM = process.env.UPSTREAM || "http://59.45.219.2:4000";
const PORT = Number(process.env.PORT || 8787);
const LOG_DIR = path.join(__dirname, "logs");
fs.mkdirSync(LOG_DIR, { recursive: true });

let seq = 0;

function contentToText(c) {
  if (typeof c === "string") return c;
  if (Array.isArray(c)) {
    return c
      .map((p) => (p && typeof p.text === "string" ? p.text : ""))
      .join("\n");
  }
  return "";
}

// 把所有 system 消息合并为第一条；位于对话中间的 system 降级为 user
function fixMessages(messages) {
  if (!Array.isArray(messages)) return { messages, changed: false };
  const out = [];
  let changed = false;
  let seenNonSystem = false;
  for (const m of messages) {
    if (m && m.role === "system") {
      changed = true;
      if (!seenNonSystem) {
        const prev = out[out.length - 1];
        if (prev && prev.role === "system") {
          prev.content =
            contentToText(prev.content) + "\n\n" + contentToText(m.content);
        } else {
          out.push({ ...m, content: contentToText(m.content) });
        }
      } else {
        out.push({ ...m, role: "user", content: contentToText(m.content) });
      }
    } else {
      seenNonSystem = true;
      out.push(m);
    }
  }
  return { messages: out, changed };
}

const server = http.createServer((req, res) => {
  const chunks = [];
  req.on("data", (c) => chunks.push(c));
  req.on("end", () => {
    let body = Buffer.concat(chunks);
    const ct = req.headers["content-type"] || "";
    let logPath = null;

    if (body.length && ct.includes("application/json")) {
      try {
        const json = JSON.parse(body.toString("utf8"));
        if (Array.isArray(json.messages)) {
          const { messages, changed } = fixMessages(json.messages);
          if (changed) {
            console.log(
              `[fix] request #${seq}: repaired system message ordering`
            );
            json.messages = messages;
          }
          logPath = path.join(LOG_DIR, `req-${String(seq).padStart(5, "0")}.json`);
          fs.writeFile(
            logPath,
            JSON.stringify({ ts: new Date().toISOString(), url: req.url, body: json }, null, 2),
            () => {}
          );
        }
        body = Buffer.from(JSON.stringify(json), "utf8");
      } catch {
        // 非 JSON 或解析失败：原样转发
      }
    }

    seq += 1;
    const up = new URL(UPSTREAM);
    const headers = { ...req.headers };
    delete headers.host;
    headers["content-length"] = Buffer.byteLength(body);

    const preq = http.request(
      {
        hostname: up.hostname,
        port: up.port || (up.protocol === "https:" ? 443 : 80),
        path: req.url,
        method: req.method,
        headers,
      },
      (pres) => {
        if (logPath) {
          console.log(`[fwd] ${req.method} ${req.url} -> ${pres.statusCode}`);
        }
        res.writeHead(pres.statusCode || 502, pres.headers);
        pres.pipe(res);
      }
    );
    preq.on("error", (err) => {
      console.error(`[err] upstream: ${err.message}`);
      if (!res.headersSent) {
        res.writeHead(502, { "content-type": "application/json" });
      }
      res.end(JSON.stringify({ error: { message: "upstream error: " + err.message } }));
    });
    preq.end(body);
  });
});

server.listen(PORT, "127.0.0.1", () => {
  console.log(`claude-proxy listening on http://127.0.0.1:${PORT} -> ${UPSTREAM}`);
});
