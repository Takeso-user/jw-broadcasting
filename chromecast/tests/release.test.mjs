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
    assert.equal(cfg.appId, "pl.sergiuszmalcew.jwvideo");
    assert.ok(cfg.minSdk >= 21 && cfg.minSdk <= 26);
    assert.ok(cfg.targetSdk >= 35);
    assert.ok(cfg.versionCode >= 1);
    assert.match(cfg.versionName || "", /^\d+\.\d+\.\d+$/);
  });

  it("configures Gradle Play Publisher, version.properties, changelog, and release runners", () => {
    const appGradle = fs.readFileSync(path.join(ROOT_DIR, "app", "build.gradle.kts"), "utf8");
    const rootGradle = fs.readFileSync(path.join(ROOT_DIR, "build.gradle.kts"), "utf8");

    assert.ok(rootGradle.includes("com.github.triplet.play"));
    assert.ok(appGradle.includes("com.github.triplet.play"));
    assert.ok(appGradle.includes("publishReleaseWithBump"));
    assert.ok(appGradle.includes("playStatus"));
    assert.ok(appGradle.includes("bumpVersionPatch"));
    assert.ok(appGradle.includes("generateReleaseNotes"));
    assert.ok(appGradle.includes("runTvEmulator"));

    for (const rel of [
      "version.properties",
      "CHANGELOG.txt",
      "upload_GPConsole.sh",
      "run_tests.sh",
      "scripts/build_apk.sh",
      "scripts/run_emulator.sh",
      "scripts/run_device.sh",
      "scripts/run_tv_emulator.sh",
      "scripts/capture_screenshots.sh",
      "scripts/verify_tv_navigation_e2e.sh",
      "../scripts/secrets.sh",
      "../scripts/generate_changelog.py",
      "../scripts/tag_release.sh",
    ]) {
      assert.ok(fs.existsSync(path.join(ROOT_DIR, rel)), `Missing expected runner/config file: ${rel}`);
    }
  });

  it("AndroidManifest.xml declares leanback=false, touchscreen=false, both launchers, tv_banner, and minimal permissions", () => {
    const manifest = parseAndroidManifest();
    const leanback = manifest.features.find((f) => f.name === "android.software.leanback");
    const touchscreen = manifest.features.find((f) => f.name === "android.hardware.touchscreen");

    assert.equal(leanback?.required, false);
    assert.equal(touchscreen?.required, false);
    assert.equal(manifest.hasLeanbackCategory, true);
    assert.equal(manifest.hasLauncherCategory, true);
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
    assert.equal(manifest.includes('android:scheme="jwvideo"'), true);
    assert.equal(manifest.includes('android:host="open"'), true);
  });

  it("uses blockFocusWhen without propagating canFocus=true to LazyColumn containers", () => {
    const mainActivity = fs.readFileSync(
      path.join(ROOT_DIR, "app", "src", "main", "java", "pl", "sergiuszmalcew", "jwvideo", "MainActivity.kt"),
      "utf8"
    );
    const playerScreen = fs.readFileSync(
      path.join(ROOT_DIR, "app", "src", "main", "java", "pl", "sergiuszmalcew", "jwvideo", "ui", "PlayerScreen.kt"),
      "utf8"
    );

    assert.ok(mainActivity.includes(".blockFocusWhen(!catalogInteractive)"));
    assert.ok(playerScreen.includes(".blockFocusWhen(activeDrawer != null)"));
    assert.equal(/\.focusProperties\s*\{\s*canFocus\s*=\s*catalogInteractive/.test(mainActivity), false);
    assert.equal(/\.focusProperties\s*\{\s*canFocus\s*=\s*activeDrawer\s*==\s*null/.test(playerScreen), false);
  });

  it("upload_GPConsole.sh publishes to both alpha and internal by default and generate_changelog writes internal.txt", () => {
    const uploadScript = fs.readFileSync(path.join(ROOT_DIR, "upload_GPConsole.sh"), "utf8");
    const changelogScript = fs.readFileSync(path.join(ROOT_DIR, "..", "scripts", "generate_changelog.py"), "utf8");

    assert.ok(uploadScript.includes("SYNC_INTERNAL_AFTER_ALPHA=true"));
    assert.ok(uploadScript.includes("./gradlew promoteReleaseArtifact -Ptrack=alpha -PpromoteTrack=internal -PnoTag=true"));
    assert.ok(changelogScript.includes('"internal.txt"'));
  });
});
