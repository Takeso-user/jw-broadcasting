import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, "..");

const DEFAULT_PORT = Number(process.env.PORT) || 3000;
const HOST = process.env.HOST || "127.0.0.1";

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".mjs": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".xml": "application/xml; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".webp": "image/webp",
  ".svg": "image/svg+xml",
  ".ico": "image/x-icon",
};

const TIZEN_SHIM_SCRIPT = `
<script>
(function () {
  const registeredKeys = new Set();
  if (!window.tizen) {
    window.tizen = {
      tvinputdevice: {
        registerKey(keyName) {
          registeredKeys.add(keyName);
          window.parent?.postMessage({ type: "tizen:registerKey", keyName }, "*");
        },
        registerKeyBatch(keyNames) {
          if (Array.isArray(keyNames)) {
            keyNames.forEach((k) => registeredKeys.add(k));
            window.parent?.postMessage({ type: "tizen:registerKeyBatch", keyNames }, "*");
          }
        },
        unregisterKey(keyName) {
          registeredKeys.delete(keyName);
        },
        getSupportedKeys() {
          return [
            { name: "Back", code: 10009 },
            { name: "MediaPlayPause", code: 10252 },
            { name: "MediaPlay", code: 415 },
            { name: "MediaPause", code: 19 },
            { name: "MediaStop", code: 413 },
            { name: "MediaFastForward", code: 417 },
            { name: "MediaRewind", code: 412 },
            { name: "MediaTrackNext", code: 10233 },
            { name: "MediaTrackPrevious", code: 10232 },
          ];
        },
      },
      application: {
        getCurrentApplication() {
          return {
            exit() {
              window.parent?.postMessage({ type: "tizen:exit" }, "*");
            },
          };
        },
      },
    };
  }

  window.addEventListener("message", (event) => {
    const data = event.data;
    if (!data || data.type !== "tv-remote:key") return;
    const evt = new KeyboardEvent("keydown", {
      key: data.key,
      code: data.code || data.key,
      bubbles: true,
      cancelable: true,
    });
    if (typeof data.keyCode === "number") {
      Object.defineProperty(evt, "keyCode", { get: () => data.keyCode });
      Object.defineProperty(evt, "which", { get: () => data.keyCode });
    }
    window.dispatchEvent(evt);
  });
})();
</script>
`;

function resolveSafePath(urlPathname) {
  const decoded = decodeURIComponent(urlPathname);
  const normalized = path.normalize(decoded).replace(/^(\.\.(\/|\\|$))+/, "");
  const fullPath = path.join(ROOT_DIR, normalized);
  if (!fullPath.startsWith(ROOT_DIR)) {
    return null;
  }
  return fullPath;
}

export function handleRequest(req, res) {
  const url = new URL(req.url || "/", `http://${req.headers?.host || `${HOST}:${DEFAULT_PORT}`}`);

  if (url.pathname === "/favicon.ico") {
    res.writeHead(204);
    res.end();
    return;
  }

  if (url.pathname === "/" || url.pathname === "/emulator") {
    const emulatorPath = path.join(__dirname, "emulator.html");
    fs.readFile(emulatorPath, "utf8", (err, html) => {
      if (err) {
        res.writeHead(500, { "Content-Type": "text/plain; charset=utf-8" });
        res.end("Failed to load emulator UI");
        return;
      }
      res.writeHead(200, {
        "Content-Type": "text/html; charset=utf-8",
        "Cache-Control": "no-store",
      });
      res.end(html);
    });
    return;
  }

  const filePath = resolveSafePath(url.pathname);
  if (!filePath) {
    res.writeHead(403, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("Forbidden");
    return;
  }

  fs.stat(filePath, (statErr, stats) => {
    if (statErr || !stats.isFile()) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("Not Found");
      return;
    }

    const ext = path.extname(filePath).toLowerCase();
    const contentType = MIME_TYPES[ext] || "application/octet-stream";

    if (url.pathname === "/index.html" && url.searchParams.get("tizenShim") === "1") {
      fs.readFile(filePath, "utf8", (readErr, html) => {
        if (readErr) {
          res.writeHead(500, { "Content-Type": "text/plain; charset=utf-8" });
          res.end("Internal Server Error");
          return;
        }
        const injected = html.includes("</head>")
          ? html.replace("</head>", `${TIZEN_SHIM_SCRIPT}</head>`)
          : `${TIZEN_SHIM_SCRIPT}${html}`;
        res.writeHead(200, {
          "Content-Type": contentType,
          "Cache-Control": "no-store",
        });
        res.end(injected);
      });
      return;
    }

    res.writeHead(200, {
      "Content-Type": contentType,
      "Cache-Control": "no-store",
    });
    fs.createReadStream(filePath).pipe(res);
  });
}

export function createAppServer() {
  return http.createServer(handleRequest);
}

function startListening(server, port) {
  server.once("error", (err) => {
    if (err.code === "EADDRINUSE" && port < DEFAULT_PORT + 20) {
      startListening(server, port + 1);
      return;
    }
    console.error("Server error:", err);
    process.exit(1);
  });

  server.listen(port, HOST, () => {
    console.log(`51" Smart TV Emulator (Видеотека) running at http://${HOST}:${port}/emulator`);
    console.log(`Raw Tizen TV app available at                http://${HOST}:${port}/index.html`);
  });
}

if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  const server = createAppServer();
  startListening(server, DEFAULT_PORT);
}
