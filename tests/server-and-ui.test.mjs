import { describe, it } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { Writable } from "node:stream";
import { fileURLToPath } from "node:url";

import { handleRequest } from "../runner/server.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, "..");

function invokeRoute(urlPath) {
  return new Promise((resolve) => {
    const chunks = [];
    let status = 200;
    let headers = {};

    const res = new Writable({
      write(chunk, _enc, cb) {
        chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk));
        cb();
      },
    });

    res.writeHead = (code, hdrs = {}) => {
      status = code;
      headers = hdrs;
      return res;
    };

    res.on("finish", () => {
      resolve({
        status,
        headers,
        body: Buffer.concat(chunks).toString("utf8"),
      });
    });

    handleRequest({ url: urlPath, headers: { host: "127.0.0.1:3000" } }, res);
  });
}

describe("runner/server.mjs HTTP handler", () => {
  it("serves 51-inch TV emulator at / and /emulator", async () => {
    for (const route of ["/", "/emulator"]) {
      const res = await invokeRoute(route);
      assert.equal(res.status, 200);
      assert.ok(res.body.includes('51"'));
      assert.ok(res.body.includes("/index.html?tizenShim=1"));
    }
  });

  it("injects Tizen remote shim only when tizenShim=1 is requested", async () => {
    const rawRes = await invokeRoute("/index.html");
    assert.equal(rawRes.status, 200);
    assert.equal(rawRes.body.includes("registerKeyBatch"), false);

    const shimRes = await invokeRoute("/index.html?tizenShim=1");
    assert.equal(shimRes.status, 200);
    assert.equal(shimRes.body.includes("registerKeyBatch"), true);
    assert.equal(shimRes.body.includes("tv-remote:key"), true);
  });

  it("serves static JS and CSS modules with correct MIME types", async () => {
    const cssRes = await invokeRoute("/css/style.css");
    assert.equal(cssRes.status, 200);
    assert.ok(cssRes.headers["Content-Type"].includes("text/css"));

    const jsRes = await invokeRoute("/js/api.js");
    assert.equal(jsRes.status, 200);
    assert.ok(jsRes.headers["Content-Type"].includes("javascript"));
  });

  it("returns 204 for /favicon.ico and 404 for missing files", async () => {
    const fav = await invokeRoute("/favicon.ico");
    assert.equal(fav.status, 204);

    const missing = await invokeRoute("/does-not-exist.xyz");
    assert.equal(missing.status, 404);
  });

  it("blocks directory traversal attempts", async () => {
    const res = await invokeRoute("/%2e%2e/%2e%2e/etc/passwd");
    assert.ok(res.status === 403 || res.status === 404);
  });
});

describe("App invariants: neutral branding, streaming-only, Tizen config", () => {
  it("uses neutral play-triangle icon without trademarked blue square badge and sets JW Video title", () => {
    const indexHtml = fs.readFileSync(path.join(ROOT, "index.html"), "utf8");
    const iconSvg = fs.readFileSync(path.join(ROOT, "assets/icon.svg"), "utf8");
    const configXml = fs.readFileSync(path.join(ROOT, "config.xml"), "utf8");
    const emulatorHtml = fs.readFileSync(path.join(ROOT, "runner/emulator.html"), "utf8");

    assert.ok(indexHtml.includes("JW Video"), "index.html should display JW Video title");
    assert.ok(configXml.includes("<name>JW Video</name>"), "config.xml should name the app JW Video");
    assert.ok(emulatorHtml.includes("JW Video"), "emulator.html should display JW Video");
    assert.equal(/\bJW\b/i.test(iconSvg), false, "assets/icon.svg must stay a neutral icon without JW text");
    assert.equal(iconSvg.includes("#4a6da7"), false, "icon.svg must not use trademarked blue square");
    assert.equal(indexHtml.includes("brand-badge"), false, "index.html must use neutral brand-mark, not square badge");
  });

  it("is strictly streaming-only with no download actions in player or app UI", () => {
    const indexHtml = fs.readFileSync(path.join(ROOT, "index.html"), "utf8");
    const playerJs = fs.readFileSync(path.join(ROOT, "js/player.js"), "utf8");
    const appJs = fs.readFileSync(path.join(ROOT, "js/app.js"), "utf8");

    assert.equal(indexHtml.includes("download"), false);
    assert.equal(/Скачать|Загрузить файл/i.test(playerJs), false);
    assert.equal(/Скачать|Варианты загрузки/i.test(appJs), false);
  });

  it("config.xml declares required Samsung Tizen TV profile and privileges", () => {
    const configXml = fs.readFileSync(path.join(ROOT, "config.xml"), "utf8");
    assert.ok(configXml.includes('name="tv-samsung"'));
    assert.ok(configXml.includes("http://tizen.org/privilege/internet"));
    assert.ok(configXml.includes("http://tizen.org/privilege/tv.inputdevice"));
    assert.ok(configXml.includes('<content src="index.html"/>'));
  });
});
