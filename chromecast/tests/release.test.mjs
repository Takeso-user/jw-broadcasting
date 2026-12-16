import { describe, it } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

import {
  parseAndroidManifest,
  parseAppGradle,
  validateStoreBundle,
  ROOT_DIR,
} from "../runner/chromecast-cli.mjs";

describe("Google Play Console (Android TV / Chromecast) release & packaging", () => {
  it("app/build.gradle.kts defines valid applicationId, SDK levels, and release version", () => {
    const cfg = parseAppGradle();
    assert.equal(cfg.appId, "com.serhiimaltsev.jwvideo");
    assert.ok(cfg.minSdk >= 21 && cfg.minSdk <= 26);
    assert.ok(cfg.targetSdk >= 35);
    assert.ok(cfg.versionCode >= 1);
    assert.equal(cfg.versionName, "1.0.0");
  });

  it("AndroidManifest.xml declares leanback, touchscreen=false, tv_banner, and minimal permissions", () => {
    const manifest = parseAndroidManifest();
    const leanback = manifest.features.find((f) => f.name === "android.software.leanback");
    const touchscreen = manifest.features.find((f) => f.name === "android.hardware.touchscreen");

    assert.equal(leanback?.required, true);
    assert.equal(touchscreen?.required, false);
    assert.equal(manifest.hasLeanbackCategory, true);
    assert.equal(manifest.banner, "@drawable/tv_banner");
    assert.deepEqual(manifest.permissions, [
      "android.permission.INTERNET",
      "android.permission.ACCESS_NETWORK_STATE",
    ]);
  });

  it("validateStoreBundle passes all Android TV icon, banner, screenshot, and metadata checks", () => {
    const report = validateStoreBundle(ROOT_DIR);
    const failed = report.checks.filter((c) => !c.ok);
    assert.deepEqual(
      failed,
      [],
      `Failed Google Play checks: ${failed.map((f) => `${f.label} (${f.detail})`).join("; ")}`
    );
    assert.equal(report.ok, true);
  });

  it("uses neutral branding and streaming-only behavior without download permissions", () => {
    const strings = fs.readFileSync(
      path.join(ROOT_DIR, "app", "src", "main", "res", "values", "strings.xml"),
      "utf8"
    );
    assert.ok(strings.includes("JW Video"));

    const manifest = fs.readFileSync(
      path.join(ROOT_DIR, "app", "src", "main", "AndroidManifest.xml"),
      "utf8"
    );
    assert.equal(manifest.includes("WRITE_EXTERNAL_STORAGE"), false);
    assert.equal(manifest.includes("READ_EXTERNAL_STORAGE"), false);
  });
});
