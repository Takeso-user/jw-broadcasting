import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
export const ROOT_DIR = path.resolve(__dirname, "..");
export const DIST_DIR = path.join(ROOT_DIR, "dist");
export const STORE_DIR = path.join(ROOT_DIR, "store");
export const KEYSTORE_DIR = path.join(ROOT_DIR, "keystore");
export const KEYSTORE_PROPS_PATH = path.join(ROOT_DIR, "keystore.properties");

export function loadEnvFile(envPath = path.join(ROOT_DIR, ".env")) {
  if (!fs.existsSync(envPath)) return {};
  const loaded = {};
  const lines = fs.readFileSync(envPath, "utf8").split(/\r?\n/);
  for (const raw of lines) {
    const line = raw.trim();
    if (!line || line.startsWith("#")) continue;
    const eq = line.indexOf("=");
    if (eq === -1) continue;
    const key = line.slice(0, eq).trim();
    const val = line.slice(eq + 1).trim().replace(/^["']|["']$/g, "");
    if (key) {
      loaded[key] = val;
      if (!(key in process.env)) {
        process.env[key] = val;
      }
    }
  }
  return loaded;
}

export function loadLocalConfig() {
  const localPath = path.join(__dirname, "config.local.json");
  if (!fs.existsSync(localPath)) return {};
  try {
    return JSON.parse(fs.readFileSync(localPath, "utf8"));
  } catch {
    return {};
  }
}

export function findJavaHome() {
  const candidates = [
    process.env.JAVA_HOME,
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home",
    "/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home",
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home",
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home",
  ].filter(Boolean);

  for (const dir of candidates) {
    if (fs.existsSync(path.join(dir, "bin", "java"))) return dir;
  }
  return null;
}

export function findAndroidSdk() {
  const home = os.homedir();
  const candidates = [
    process.env.ANDROID_HOME,
    process.env.ANDROID_SDK_ROOT,
    path.join(home, "Library", "Android", "sdk"),
    path.join(home, "Android", "Sdk"),
  ].filter(Boolean);

  for (const dir of candidates) {
    if (fs.existsSync(path.join(dir, "platform-tools"))) return dir;
  }
  return null;
}

export function findAdbBinary() {
  const sdk = findAndroidSdk();
  if (sdk) {
    const adb = path.join(sdk, "platform-tools", "adb");
    if (fs.existsSync(adb)) return adb;
  }
  const which = spawnSync("which", ["adb"], { encoding: "utf8" });
  if (which.status === 0 && which.stdout.trim()) {
    return which.stdout.trim().split("\n")[0];
  }
  return null;
}

export function findKeytoolBinary() {
  const javaHome = findJavaHome();
  if (javaHome) {
    const kt = path.join(javaHome, "bin", "keytool");
    if (fs.existsSync(kt)) return kt;
  }
  const which = spawnSync("which", ["keytool"], { encoding: "utf8" });
  if (which.status === 0 && which.stdout.trim()) {
    return which.stdout.trim().split("\n")[0];
  }
  return null;
}

export function parseAndroidManifest(manifestPath = path.join(ROOT_DIR, "app", "src", "main", "AndroidManifest.xml")) {
  const xml = fs.readFileSync(manifestPath, "utf8");
  const permissions = [...xml.matchAll(/<uses-permission\b[^>]*android:name="([^"]+)"/gi)].map((m) => m[1]);
  const features = [...xml.matchAll(/<uses-feature\b[^>]*android:name="([^"]+)"[^>]*android:required="([^"]+)"/gi)].map(
    (m) => ({ name: m[1], required: m[2] === "true" })
  );
  const hasLeanbackCategory = /android\.intent\.category\.LEANBACK_LAUNCHER/.test(xml);
  const hasLauncherCategory = /android\.intent\.category\.LAUNCHER/.test(xml);
  const bannerMatch = xml.match(/android:banner="([^"]+)"/);

  return {
    permissions,
    features,
    hasLeanbackCategory,
    hasLauncherCategory,
    banner: bannerMatch?.[1] || null,
  };
}

export function parseVersionProperties(versionPath = path.join(ROOT_DIR, "version.properties")) {
  if (!fs.existsSync(versionPath)) return null;
  const props = {};
  for (const raw of fs.readFileSync(versionPath, "utf8").split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith("#") || !line.includes("=")) continue;
    const eq = line.indexOf("=");
    props[line.slice(0, eq).trim()] = line.slice(eq + 1).trim();
  }
  const major = Number(props.VERSION_MAJOR ?? 0);
  const minor = Number(props.VERSION_MINOR ?? 0);
  const patch = Number(props.VERSION_PATCH ?? 0);
  const code = Number(props.VERSION_CODE ?? 0);
  if (!code) return null;
  return {
    versionCode: code,
    versionName: `${major}.${minor}.${patch}`,
    releaseDate: props.RELEASE_DATE || null,
  };
}

export function parseAppGradle(gradlePath = path.join(ROOT_DIR, "app", "build.gradle.kts")) {
  const txt = fs.readFileSync(gradlePath, "utf8");
  const appId = txt.match(/applicationId\s*=\s*"([^"]+)"/)?.[1] || null;
  const namespace = txt.match(/namespace\s*=\s*"([^"]+)"/)?.[1] || null;
  const minSdk = Number(txt.match(/minSdk\s*=\s*(\d+)/)?.[1] || 0);
  const targetSdk = Number(txt.match(/targetSdk\s*=\s*(\d+)/)?.[1] || 0);
  const compileSdk = Number(txt.match(/compileSdk\s*=\s*(\d+)/)?.[1] || 0);
  const versionFromProps = parseVersionProperties(path.join(path.dirname(path.dirname(gradlePath)), "version.properties"));
  const versionCode = versionFromProps?.versionCode || Number(txt.match(/versionCode\s*=\s*(\d+)/)?.[1] || 0);
  const versionName = versionFromProps?.versionName || txt.match(/versionName\s*=\s*"([^"]+)"/)?.[1] || null;

  return { appId, namespace, minSdk, targetSdk, compileSdk, versionCode, versionName };
}

export function readPngDimensions(filePath) {
  const buf = fs.readFileSync(filePath);
  if (buf.length < 26 || buf.readUInt32BE(0) !== 0x89504e47) return null;
  return {
    width: buf.readUInt32BE(16),
    height: buf.readUInt32BE(20),
    colorType: buf[25],
    bytes: buf.length,
  };
}

export function readJpegDimensions(filePath) {
  const buf = fs.readFileSync(filePath);
  if (buf.length < 4 || buf[0] !== 0xff || buf[1] !== 0xd8) return null;
  let offset = 2;
  while (offset + 8 < buf.length) {
    if (buf[offset] !== 0xff) {
      offset++;
      continue;
    }
    const marker = buf[offset + 1];
    if (marker === 0xd8 || marker === 0xd9 || marker === 0x01 || (marker >= 0xd0 && marker <= 0xd7)) {
      offset += 2;
      continue;
    }
    const len = buf.readUInt16BE(offset + 2);
    if (marker >= 0xc0 && marker <= 0xc3 && offset + 9 < buf.length) {
      return {
        height: buf.readUInt16BE(offset + 5),
        width: buf.readUInt16BE(offset + 7),
        bytes: buf.length,
      };
    }
    offset += 2 + len;
  }
  return null;
}

export function validateStoreBundle(rootDir = ROOT_DIR) {
  const checks = [];
  const add = (ok, label, detail = "") => checks.push({ ok, label, detail });

  // 1. Gradle build config
  const gradleCfg = parseAppGradle(path.join(rootDir, "app", "build.gradle.kts"));
  add(
    Boolean(gradleCfg.appId && /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$/.test(gradleCfg.appId)),
    "app/build.gradle.kts valid applicationId",
    gradleCfg.appId || "missing"
  );
  add(gradleCfg.minSdk >= 21 && gradleCfg.targetSdk >= 35, "SDK levels (minSdk>=21, targetSdk>=35)", `min=${gradleCfg.minSdk}, target=${gradleCfg.targetSdk}`);
  add(gradleCfg.versionCode >= 1 && Boolean(gradleCfg.versionName), "versionCode & versionName", `v${gradleCfg.versionName} (${gradleCfg.versionCode})`);

  // 2. AndroidManifest.xml Android TV requirements
  const manifest = parseAndroidManifest(path.join(rootDir, "app", "src", "main", "AndroidManifest.xml"));
  const leanback = manifest.features.find((f) => f.name === "android.software.leanback");
  const touchscreen = manifest.features.find((f) => f.name === "android.hardware.touchscreen");
  add(
    Boolean(leanback && leanback.required === false),
    "AndroidManifest leanback required=false (Phone + Android TV)",
    String(leanback?.required)
  );
  add(Boolean(touchscreen && !touchscreen.required), "AndroidManifest touchscreen required=false", String(touchscreen?.required));
  add(manifest.hasLeanbackCategory, "AndroidManifest LEANBACK_LAUNCHER intent-filter");
  add(manifest.hasLauncherCategory, "AndroidManifest LAUNCHER intent-filter");
  add(manifest.banner === "@drawable/tv_banner", "AndroidManifest tv_banner declared", manifest.banner || "missing");
  add(
    manifest.permissions.includes("android.permission.INTERNET") &&
      manifest.permissions.includes("android.permission.ACCESS_NETWORK_STATE") &&
      manifest.permissions.length === 2,
    "AndroidManifest minimal permissions (INTERNET + ACCESS_NETWORK_STATE)",
    manifest.permissions.join(", ")
  );

  // 3. In-app TV banner & Play Store icons
  const pngSpecs = [
    { file: "app/src/main/res/drawable-xhdpi/tv_banner.png", w: 320, h: 180 },
    { file: "store/icons/app-icon-512x512.png", w: 512, h: 512 },
    { file: "store/icons/feature-graphic-1024x500.png", w: 1024, h: 500 },
    { file: "store/icons/tv-banner-1280x720.png", w: 1280, h: 720 },
  ];
  for (const spec of pngSpecs) {
    const full = path.join(rootDir, spec.file);
    if (!fs.existsSync(full)) {
      add(false, spec.file, "missing");
      continue;
    }
    const meta = readPngDimensions(full);
    add(
      Boolean(meta && meta.width === spec.w && meta.height === spec.h),
      spec.file,
      meta ? `${meta.width}×${meta.height}, ${(meta.bytes / 1024).toFixed(1)} KB` : "invalid PNG"
    );
  }

  // 4. Play Store Android TV screenshots (1920x1080 JPG, >= 4)
  const shotsDir = path.join(rootDir, "store", "screenshots");
  const jpgs = fs.existsSync(shotsDir)
    ? fs.readdirSync(shotsDir).filter((f) => /\.jpe?g$/i.test(f)).sort()
    : [];
  add(jpgs.length >= 4, "store/screenshots count (>= 4 JPG)", `${jpgs.length} file(s)`);
  for (const jpg of jpgs) {
    const meta = readJpegDimensions(path.join(shotsDir, jpg));
    const ok = Boolean(meta && meta.width === 1920 && meta.height === 1080);
    add(ok, `store/screenshots/${jpg}`, meta ? `${meta.width}×${meta.height}` : "invalid JPG");
  }

  // 5. Metadata limits (Play Console: title <= 30, shortDescription <= 80)
  const metaPath = path.join(rootDir, "store", "metadata.json");
  if (fs.existsSync(metaPath)) {
    const meta = JSON.parse(fs.readFileSync(metaPath, "utf8"));
    for (const [lang, loc] of Object.entries(meta.localizations || {})) {
      add(
        Boolean(loc.title && loc.title.length <= 30),
        `metadata.json [${lang}] title <= 30 chars`,
        `${loc.title?.length || 0} chars`
      );
      add(
        Boolean(loc.shortDescription && loc.shortDescription.length <= 80),
        `metadata.json [${lang}] shortDescription <= 80 chars`,
        `${loc.shortDescription?.length || 0} chars`
      );
    }
  } else {
    add(false, "store/metadata.json", "missing");
  }

  for (const doc of ["store/metadata.md", "store/privacy-policy.md", "store/DEPLOY_AND_PUBLISH.md"]) {
    add(fs.existsSync(path.join(rootDir, doc)), doc, fs.existsSync(path.join(rootDir, doc)) ? "ready" : "missing");
  }

  return {
    ok: checks.every((c) => c.ok),
    checks,
    gradleConfig: gradleCfg,
  };
}

function buildGradleEnv() {
  const env = { ...process.env };
  const javaHome = findJavaHome();
  if (javaHome) env.JAVA_HOME = javaHome;
  const sdk = findAndroidSdk();
  if (sdk) env.ANDROID_HOME = sdk;
  return env;
}

function ensureLocalProperties() {
  const sdk = findAndroidSdk();
  const localProps = path.join(ROOT_DIR, "local.properties");
  if (sdk && !fs.existsSync(localProps)) {
    fs.writeFileSync(localProps, `sdk.dir=${sdk}\n`, "utf8");
  }
}

function runBin(bin, args, { cwd = ROOT_DIR, env = process.env } = {}) {
  console.log(`\n$ ${path.basename(bin)} ${args.join(" ")}`);
  const res = spawnSync(bin, args, { cwd, env, stdio: "inherit" });
  return res.status === 0;
}

function runGradle(tasks) {
  ensureLocalProperties();
  const gradlew = path.join(ROOT_DIR, process.platform === "win32" ? "gradlew.bat" : "gradlew");
  if (!fs.existsSync(gradlew)) {
    console.error("[!] gradlew not found in chromecast/.");
    return false;
  }
  return runBin(gradlew, [...tasks, "--no-daemon"], {
    cwd: ROOT_DIR,
    env: buildGradleEnv(),
  });
}

function copyArtifactsToDist() {
  fs.mkdirSync(DIST_DIR, { recursive: true });
  const copies = [
    {
      src: path.join(ROOT_DIR, "app", "build", "outputs", "apk", "debug", "app-debug.apk"),
      dest: path.join(DIST_DIR, "JWVideo-debug.apk"),
    },
    {
      src: path.join(ROOT_DIR, "app", "build", "outputs", "apk", "release", "app-release.apk"),
      dest: path.join(DIST_DIR, "JWVideo-release.apk"),
    },
    {
      src: path.join(ROOT_DIR, "app", "build", "outputs", "apk", "release", "app-release-unsigned.apk"),
      dest: path.join(DIST_DIR, "JWVideo-release-unsigned.apk"),
    },
    {
      src: path.join(ROOT_DIR, "app", "build", "outputs", "bundle", "release", "app-release.aab"),
      dest: path.join(DIST_DIR, "JWVideo-release.aab"),
    },
  ];
  const copied = [];
  for (const item of copies) {
    if (fs.existsSync(item.src)) {
      fs.copyFileSync(item.src, item.dest);
      copied.push(item.dest);
    }
  }
  return copied;
}

function initKeystore() {
  const keystorePath = path.join(KEYSTORE_DIR, "upload-keystore.jks");
  if (fs.existsSync(keystorePath) && fs.existsSync(KEYSTORE_PROPS_PATH)) {
    console.log(`✓ Upload keystore already exists: ${keystorePath}`);
    return true;
  }
  const keytool = findKeytoolBinary();
  if (!keytool) {
    console.error("[!] `keytool` not found. Install JDK / Android Studio JBR.");
    return false;
  }
  fs.mkdirSync(KEYSTORE_DIR, { recursive: true });
  const storePass = process.env.JW_KEYSTORE_PASSWORD || "jwvideo-chromecast-upload-2026";
  const keyPass = process.env.JW_KEY_PASSWORD || storePass;
  const alias = process.env.JW_KEY_ALIAS || "jwvideo-upload";

  const ok = runBin(keytool, [
    "-genkeypair",
    "-v",
    "-keystore",
    keystorePath,
    "-alias",
    alias,
    "-keyalg",
    "RSA",
    "-keysize",
    "2048",
    "-validity",
    "10000",
    "-storepass",
    storePass,
    "-keypass",
    keyPass,
    "-dname",
    "CN=Serhii Maltsev, OU=JW Video TV, O=Serhii Maltsev, L=Krakow, ST=Malopolska, C=PL",
  ]);
  if (!ok) return false;

  fs.writeFileSync(
    KEYSTORE_PROPS_PATH,
    [
      "storeFile=keystore/upload-keystore.jks",
      `storePassword=${storePass}`,
      `keyAlias=${alias}`,
      `keyPassword=${keyPass}`,
      "",
    ].join("\n"),
    "utf8"
  );
  console.log(`\n✓ Created upload keystore: ${keystorePath}`);
  console.log(`✓ Created gitignored signing config: ${KEYSTORE_PROPS_PATH}`);
  return true;
}

function connectChromecast(ip, port = 5555) {
  const adb = findAdbBinary();
  if (!adb) {
    console.error("[!] `adb` not found. Install Android SDK Platform-Tools.");
    return false;
  }
  if (!ip) {
    console.error("[!] Provide Chromecast IP, e.g.: npm run tv:connect -- 192.168.1.60");
    return false;
  }
  const target = ip.includes(":") ? ip : `${ip}:${port}`;
  const ok = runBin(adb, ["connect", target]);
  runBin(adb, ["devices", "-l"]);
  return ok;
}

function deployToChromecast(ip, port = 5555) {
  const adb = findAdbBinary();
  if (!adb) {
    console.error("[!] `adb` not found.");
    process.exit(1);
  }
  if (!runGradle(["assembleDebug"])) process.exit(1);
  copyArtifactsToDist();

  const apkPath = path.join(DIST_DIR, "JWVideo-debug.apk");
  if (!fs.existsSync(apkPath)) {
    console.error("[!] Debug APK missing after build.");
    process.exit(1);
  }

  let targetArgs = [];
  if (ip) {
    if (!connectChromecast(ip, port)) process.exit(1);
    const target = ip.includes(":") ? ip : `${ip}:${port}`;
    targetArgs = ["-s", target];
  }

  if (!runBin(adb, [...targetArgs, "install", "-r", apkPath])) process.exit(1);
  const cfg = parseAppGradle();
  const launchComponent = `${cfg.appId}.debug/${cfg.namespace}.MainActivity`;
  runBin(adb, [...targetArgs, "shell", "am", "start", "-n", launchComponent]);
}

function parseCliArgs(argv) {
  const args = argv.slice(2);
  const command = args[0] || "help";
  const positionals = [];
  const flags = {};
  for (let i = 1; i < args.length; i++) {
    const cur = args[i];
    if (cur.startsWith("--")) {
      const key = cur.slice(2);
      const next = args[i + 1];
      if (next && !next.startsWith("--")) {
        flags[key] = next;
        i++;
      } else {
        flags[key] = true;
      }
    } else {
      positionals.push(cur);
    }
  }
  return { command, positionals, flags };
}

if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  loadEnvFile();
  const localCfg = loadLocalConfig();
  const { command, positionals, flags } = parseCliArgs(process.argv);
  const ip = positionals[0] || flags.ip || process.env.CHROMECAST_IP || localCfg.chromecastIp || "";
  const port = Number(flags.port || process.env.CHROMECAST_ADB_PORT || localCfg.adbPort || 5555);

  switch (command) {
    case "keystore:init":
      if (!initKeystore()) process.exit(1);
      break;
    case "build:debug":
      if (!runGradle(["assembleDebug"])) process.exit(1);
      console.log("Artifacts:", copyArtifactsToDist());
      break;
    case "build:aab":
      if (!runGradle(["bundleRelease"])) process.exit(1);
      console.log("Artifacts:", copyArtifactsToDist());
      break;
    case "build:release":
      if (!runGradle(["bundleRelease", "assembleRelease"])) process.exit(1);
      console.log("Artifacts:", copyArtifactsToDist());
      break;
    case "connect":
      if (!connectChromecast(ip, port)) process.exit(1);
      break;
    case "deploy":
      deployToChromecast(ip, port);
      break;
    case "test:unit":
      if (!runGradle(["testDebugUnitTest"])) process.exit(1);
      break;
    case "test": {
      const okUnit = runGradle(["testDebugUnitTest"]);
      const okRelease = runBin(process.execPath, ["--test", "tests/release.test.mjs"]);
      if (!okUnit || !okRelease) process.exit(1);
      break;
    }
    case "store:prepare": {
      console.log("=== Google Play Console (Android TV / Chromecast) — Pre-Flight & Build ===\n");
      const report = validateStoreBundle();
      for (const c of report.checks) {
        console.log(`${c.ok ? "✓" : "✗"} ${c.label}${c.detail ? `  (${c.detail})` : ""}`);
      }
      if (!report.ok) process.exit(1);
      if (!runGradle(["bundleRelease", "assembleRelease"])) process.exit(1);
      const copied = copyArtifactsToDist();
      console.log("\n✓ Release artifacts ready in chromecast/dist/:");
      copied.forEach((f) => console.log(`  - ${path.relative(ROOT_DIR, f)}`));
      break;
    }
    case "store:open": {
      const url = "https://play.google.com/console";
      const opener = process.platform === "darwin" ? "open" : process.platform === "win32" ? "start" : "xdg-open";
      spawnSync(opener, [url], { stdio: "inherit" });
      break;
    }
    default:
      console.log(`Usage: node runner/chromecast-cli.mjs <command> [options]

Commands:
  keystore:init              Generate local release upload keystore (gitignored)
  build:debug                Build debug APK -> dist/JWVideo-debug.apk
  build:aab                  Build release Android App Bundle -> dist/JWVideo-release.aab
  build:release              Build release .aab + .apk -> dist/
  connect <IP>               Connect to Chromecast with Google TV via ADB
  deploy [IP]                Build, install, and launch debug APK on Chromecast
  test:unit                  Run Kotlin JVM unit tests
  test                       Run Kotlin JVM unit tests + Google Play release tests
  store:prepare              Validate Play Store assets & build signed release .aab/.apk
  store:open                 Open Google Play Console in browser
`);
      break;
  }
}
