import { describe, it } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

import {
  parseConfigXml,
  stageProductionApp,
  validateStoreBundle,
  ROOT_DIR,
} from "../runner/tizen-cli.mjs";

describe("Samsung TV Seller Office release & packaging", () => {
  it("parseConfigXml extracts valid 10-char package ID, tv-samsung profile, and minimal privileges", () => {
    const cfg = parseConfigXml();
    assert.equal(cfg.name, "JW Video");
    assert.equal(cfg.profile, "tv-samsung");
    assert.match(cfg.packageId, /^[A-Za-z0-9]{10}$/);
    assert.ok(cfg.appId.startsWith(`${cfg.packageId}.`));
    assert.deepEqual(cfg.privileges, [
      "http://tizen.org/privilege/internet",
      "http://tizen.org/privilege/tv.inputdevice",
    ]);
  });

  it("stageProductionApp bundles classic Tizen 5.5-compatible JS and excludes runner/tests/store", () => {
    const tmpStage = fs.mkdtempSync(path.join(os.tmpdir(), "jw-video-stage-"));
    try {
      stageProductionApp(ROOT_DIR, tmpStage);
      assert.equal(fs.existsSync(path.join(tmpStage, "config.xml")), true);
      assert.equal(fs.existsSync(path.join(tmpStage, "index.html")), true);
      assert.equal(fs.existsSync(path.join(tmpStage, "css", "style.css")), true);
      assert.equal(fs.existsSync(path.join(tmpStage, "js", "bundle.js")), true);
      assert.equal(fs.existsSync(path.join(tmpStage, "assets", "icon.png")), true);

      const stagedHtml = fs.readFileSync(path.join(tmpStage, "index.html"), "utf8");
      assert.equal(stagedHtml.includes('type="module"'), false, "Tizen file:// must use classic script, not ES module");
      assert.ok(stagedHtml.includes('src="js/bundle.js"'));

      const bundle = fs.readFileSync(path.join(tmpStage, "js", "bundle.js"), "utf8");
      // Validate JS parses cleanly
      assert.doesNotThrow(() => new Function(bundle));
      // Ensure Chromium 69 / Tizen 5.5 compatibility
      assert.equal(/\?\.|\?\?|\.replaceAll\(|Promise\.allSettled/.test(bundle), false);

      const css = fs.readFileSync(path.join(tmpStage, "css", "style.css"), "utf8");
      assert.equal(/\binset\s*:|\baspect-ratio\s*:|\bclamp\(/.test(css), false);

      // Must NOT leak dev, test, or store files into .wgt bundle
      assert.equal(fs.existsSync(path.join(tmpStage, "runner")), false);
      assert.equal(fs.existsSync(path.join(tmpStage, "tests")), false);
      assert.equal(fs.existsSync(path.join(tmpStage, "store")), false);
      assert.equal(fs.existsSync(path.join(tmpStage, "package.json")), false);
    } finally {
      fs.rmSync(tmpStage, { recursive: true, force: true });
    }
  });

  it("validateStoreBundle passes all Samsung Apps TV Seller Office icon, screenshot, and metadata checks", () => {
    const report = validateStoreBundle(ROOT_DIR);
    const failed = report.checks.filter((c) => !c.ok);
    assert.deepEqual(
      failed,
      [],
      `Failed Seller Office checks: ${failed.map((f) => `${f.label} (${f.detail})`).join("; ")}`
    );
    assert.equal(report.ok, true);
  });
});
