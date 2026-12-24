import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
export const ROOT_DIR = path.resolve(__dirname, "..");
export const DIST_DIR = path.join(ROOT_DIR, "dist");
export const STAGE_DIR = path.join(DIST_DIR, "app");
export const STORE_DIR = path.join(ROOT_DIR, "store");

export const APP_PRODUCTION_ENTRIES = [
  "config.xml",
  "index.html",
  "css",
  "js",
  "assets",
];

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

export function findTizenBinary(binaryName) {
  const candidates = [];
  if (process.env.TIZEN_STUDIO_HOME) {
    const base = process.env.TIZEN_STUDIO_HOME;
    candidates.push(
      path.join(base, "tools", binaryName),
      path.join(base, "tools", "ide", "bin", binaryName)
    );
  }
  const home = os.homedir();
  candidates.push(
    path.join(home, "tizen-studio", "tools", binaryName),
    path.join(home, "tizen-studio", "tools", "ide", "bin", binaryName),
    path.join("/opt", "tizen-studio", "tools", binaryName),
    path.join("/opt", "tizen-studio", "tools", "ide", "bin", binaryName),
    path.join("/Applications", "tizen-studio", "tools", binaryName),
    path.join("/Applications", "tizen-studio", "tools", "ide", "bin", binaryName)
  );

  for (const fullPath of candidates) {
    if (fs.existsSync(fullPath)) return fullPath;
  }

  const which = spawnSync("which", [binaryName], { encoding: "utf8" });
  if (which.status === 0 && which.stdout.trim()) {
    return which.stdout.trim().split("\n")[0];
  }
  return null;
}

export function parseConfigXml(xmlPath = path.join(ROOT_DIR, "config.xml")) {
  const xml = fs.readFileSync(xmlPath, "utf8");
  const appMatch = xml.match(/<tizen:application\b[^>]*id="([^"]+)"[^>]*package="([^"]+)"/i);
  const nameMatch = xml.match(/<name>([^<]+)<\/name>/i);
  const versionMatch = xml.match(/<widget\b[^>]*version="([^"]+)"/i);
  const profileMatch = xml.match(/<tizen:profile\b[^>]*name="([^"]+)"/i);
  const privileges = [...xml.matchAll(/<tizen:privilege\b[^>]*name="([^"]+)"/gi)].map((m) => m[1]);

  return {
    appId: appMatch?.[1] || null,
    packageId: appMatch?.[2] || null,
    name: nameMatch?.[1]?.trim() || null,
    version: versionMatch?.[1] || null,
    profile: profileMatch?.[1] || null,
    privileges,
  };
}

export function readPngDimensions(filePath) {
  const buf = fs.readFileSync(filePath);
  // PNG signature: 89 50 4E 47 0D 0A 1A 0A, IHDR width at offset 16, height at 20, colorType at 25
  if (buf.length < 26 || buf.readUInt32BE(0) !== 0x89504e47) return null;
  return {
    width: buf.readUInt32BE(16),
    height: buf.readUInt32BE(20),
    colorType: buf[25], // 2 = RGB (24-bit), 6 = RGBA (32-bit)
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
    // SOF0..SOF3 (baseline / extended / progressive)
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

export function bundleForTizenTv(rootDir, stageDir) {
  const order = ["i18n.js", "api.js", "navigation.js", "player.js", "app.js"];
  const parts = [];

  for (const file of order) {
    const srcPath = path.join(rootDir, "js", file);
    let code = fs.readFileSync(srcPath, "utf8");
    // Strip ES module import blocks and `export ` keywords so the bundle runs
    // as a classic script over Tizen's `file://` origin without CORS errors.
    code = code.replace(/^\s*import\s+[\s\S]*?from\s+["'][^"']+["'];?\s*$/gm, "");
    code = code.replace(/^export\s+(?=(?:async\s+)?(?:function|class|const|let|var)\b)/gm, "");
    parts.push(`// --- ${file} ---\n${code.trim()}`);
  }

  const bundle = `(function () {\n"use strict";\n\n${parts.join("\n\n")}\n})();\n`;
  const stageJsDir = path.join(stageDir, "js");
  fs.rmSync(stageJsDir, { recursive: true, force: true });
  fs.mkdirSync(stageJsDir, { recursive: true });
  fs.writeFileSync(path.join(stageJsDir, "bundle.js"), bundle, "utf8");

  const indexPath = path.join(stageDir, "index.html");
  const indexHtml = fs.readFileSync(indexPath, "utf8");
  const patchedHtml = indexHtml.replace(
    /<script\s+type="module"\s+src="js\/app\.js"\s*><\/script>/i,
    '<script src="js/bundle.js"></script>'
  );
  fs.writeFileSync(indexPath, patchedHtml, "utf8");
  return path.join(stageJsDir, "bundle.js");
}

export function stageProductionApp(rootDir = ROOT_DIR, stageDir = STAGE_DIR) {
  fs.rmSync(stageDir, { recursive: true, force: true });
  fs.mkdirSync(stageDir, { recursive: true });

  for (const entry of APP_PRODUCTION_ENTRIES) {
    const src = path.join(rootDir, entry);
    const dest = path.join(stageDir, entry);
    if (!fs.existsSync(src)) {
      throw new Error(`Missing required app entry: ${entry}`);
    }
    fs.cpSync(src, dest, { recursive: true });
  }

  bundleForTizenTv(rootDir, stageDir);
  return stageDir;
}

export function validateStoreBundle(rootDir = ROOT_DIR) {
  const checks = [];
  const add = (ok, label, detail = "") => checks.push({ ok, label, detail });

  // 1. config.xml checks
  const cfgPath = path.join(rootDir, "config.xml");
  const cfg = parseConfigXml(cfgPath);
  add(
    Boolean(cfg.packageId && /^[A-Za-z0-9]{10}$/.test(cfg.packageId)),
    "config.xml 10-char package ID",
    cfg.packageId || "missing"
  );
  add(
    cfg.profile === "tv-samsung",
    "config.xml profile = tv-samsung",
    cfg.profile || "missing"
  );
  add(
    Boolean(cfg.appId && cfg.name && cfg.version),
    "config.xml appId / name / version",
    `${cfg.appId} · ${cfg.name} v${cfg.version}`
  );
  add(
    cfg.privileges.includes("http://tizen.org/privilege/internet") &&
      cfg.privileges.includes("http://tizen.org/privilege/tv.inputdevice"),
    "config.xml minimal privileges",
    cfg.privileges.join(", ")
  );

  // 2. Seller Office Icons
  const iconSpecs = [
    { file: "store/icons/icon-512x423.png", w: 512, h: 423, maxKb: 300, colorType: null },
    { file: "store/icons/icon-1920x1080-fg.png", w: 1920, h: 1080, maxKb: 300, colorType: 6 },
    { file: "store/icons/icon-1920x1080-bg.png", w: 1920, h: 1080, maxKb: 300, colorType: 2 },
  ];

  for (const spec of iconSpecs) {
    const full = path.join(rootDir, spec.file);
    if (!fs.existsSync(full)) {
      add(false, spec.file, "file missing");
      continue;
    }
    const meta = readPngDimensions(full);
    const kb = meta ? +(meta.bytes / 1024).toFixed(1) : 0;
    const sizeOk = Boolean(meta && meta.width === spec.w && meta.height === spec.h && kb <= spec.maxKb);
    const colorOk = spec.colorType === null || meta?.colorType === spec.colorType;
    add(
      sizeOk && colorOk,
      spec.file,
      meta ? `${meta.width}×${meta.height}, ${kb} KB, colorType=${meta.colorType}` : "invalid PNG"
    );
  }

  // 3. Seller Office Screenshots (1920x1080 or 1280x720 JPG < 500 KB, at least 4)
  const shotsDir = path.join(rootDir, "store/screenshots");
  const jpgs = fs.existsSync(shotsDir)
    ? fs.readdirSync(shotsDir).filter((f) => /\.jpe?g$/i.test(f)).sort()
    : [];
  add(jpgs.length >= 4, "store/screenshots count (>= 4 JPG)", `${jpgs.length} file(s)`);

  for (const jpg of jpgs) {
    const full = path.join(shotsDir, jpg);
    const meta = readJpegDimensions(full);
    const kb = meta ? +(meta.bytes / 1024).toFixed(1) : 0;
    const dimsOk = Boolean(
      meta &&
        ((meta.width === 1920 && meta.height === 1080) ||
          (meta.width === 1280 && meta.height === 720)) &&
        kb <= 500
    );
    add(dimsOk, `store/screenshots/${jpg}`, meta ? `${meta.width}×${meta.height}, ${kb} KB` : "invalid JPG");
  }

  // 4. Store metadata & privacy policy
  for (const doc of ["store/metadata.json", "store/metadata.md", "store/privacy-policy.md", "store/DEPLOY_AND_PUBLISH.md"]) {
    add(fs.existsSync(path.join(rootDir, doc)), doc, fs.existsSync(path.join(rootDir, doc)) ? "ready" : "missing");
  }

  return {
    ok: checks.every((c) => c.ok),
    checks,
    config: cfg,
  };
}

function runBin(bin, args, { cwd = ROOT_DIR } = {}) {
  console.log(`\n$ ${path.basename(bin)} ${args.join(" ")}`);
  const res = spawnSync(bin, args, { cwd, stdio: "inherit" });
  return res.status === 0;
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

function buildWgt({ profile }) {
  const tizenBin = findTizenBinary("tizen");
  const stageDir = stageProductionApp();
  console.log(`Staged clean production app -> ${path.relative(ROOT_DIR, stageDir)}`);

  if (!tizenBin) {
    console.error("\n[!] Tizen CLI (`tizen`) not found.");
    console.error("    Install Tizen Studio -> Main SDK -> Tizen SDK tools & Extension SDK -> TV Extensions + Samsung Certificate Extension.");
    console.error("    Or set TIZEN_STUDIO_HOME=/path/to/tizen-studio");
    return null;
  }

  const okBuild = runBin(tizenBin, ["build-web", "--", stageDir]);
  if (!okBuild) return null;

  const buildResultDir = path.join(stageDir, ".buildResult");
  const packageSource = fs.existsSync(buildResultDir) ? buildResultDir : stageDir;

  // Remove stale .wgt files before packaging
  if (fs.existsSync(DIST_DIR)) {
    for (const f of fs.readdirSync(DIST_DIR)) {
      if (f.endsWith(".wgt")) fs.rmSync(path.join(DIST_DIR, f), { force: true });
    }
  }

  const pkgArgs = ["package", "-t", "wgt"];
  if (profile) {
    pkgArgs.push("-s", profile);
  }
  pkgArgs.push("-o", DIST_DIR, "--", packageSource);

  const okPkg = runBin(tizenBin, pkgArgs);
  if (!okPkg) {
    console.error("\n[!] Packaging failed. Make sure you created a Samsung Certificate Profile in Tizen Studio Certificate Manager");
    console.error("    and pass it via `--profile <ProfileName>` or `TIZEN_CERT_PROFILE` or `runner/config.local.json`.");
    return null;
  }

  const wgtFiles = fs.readdirSync(DIST_DIR).filter((f) => f.endsWith(".wgt"));
  if (!wgtFiles.length) return null;
  let wgtPath = path.join(DIST_DIR, wgtFiles[0]);
  // Tizen TV pkgcmd fails if the .wgt filename contains spaces
  if (/\s/.test(wgtFiles[0])) {
    const cleanName = wgtFiles[0].replace(/\s+/g, "");
    const cleanPath = path.join(DIST_DIR, cleanName);
    fs.renameSync(wgtPath, cleanPath);
    wgtPath = cleanPath;
  }
  console.log(`\n✓ Signed Tizen package ready: ${wgtPath}`);
  return wgtPath;
}

function connectTv(tvIp) {
  const sdbBin = findTizenBinary("sdb");
  if (!sdbBin) {
    console.error("[!] `sdb` not found. Install Tizen Studio SDK tools or set TIZEN_STUDIO_HOME.");
    return false;
  }
  if (!tvIp) {
    console.error("[!] Provide your Samsung TV IP address, e.g.: npm run tv:connect -- 192.168.1.50");
    return false;
  }
  const ok = runBin(sdbBin, ["connect", tvIp]);
  runBin(sdbBin, ["devices"]);
  return ok;
}

function getTvDuid(tvIp) {
  const sdbBin = findTizenBinary("sdb");
  if (!sdbBin) {
    console.error("[!] `sdb` not found. Install Tizen Studio SDK tools or set TIZEN_STUDIO_HOME.");
    return false;
  }
  if (tvIp) {
    runBin(sdbBin, ["connect", tvIp]);
  }
  const target = tvIp && !tvIp.includes(":") ? `${tvIp}:26101` : tvIp;
  const args = target ? ["-s", target, "shell", "0", "getduid"] : ["shell", "0", "getduid"];
  return runBin(sdbBin, args);
}

function deployToTv({ tvIp, profile }) {
  const cfg = parseConfigXml();
  const sdbBin = findTizenBinary("sdb");
  const tizenBin = findTizenBinary("tizen");

  if (!sdbBin || !tizenBin) {
    console.error("[!] Tizen CLI (`tizen`) and `sdb` are required for physical TV deployment.");
    console.error("    Open Tizen Studio Package Manager -> install TV Extensions, Samsung Certificate Extension, and Tizen SDK tools.");
    process.exit(1);
  }
  if (!tvIp) {
    console.error("[!] Provide your Samsung TV IP address, e.g.: npm run tv:deploy -- 192.168.1.50");
    process.exit(1);
  }

  const wgtPath = buildWgt({ profile });
  if (!wgtPath) process.exit(1);

  if (!connectTv(tvIp)) process.exit(1);

  // Resolve target name from `sdb devices`
  const devOut = spawnSync(sdbBin, ["devices"], { encoding: "utf8" }).stdout || "";
  const matchLine = devOut.split("\n").find((l) => l.includes(tvIp));
  const targetName = matchLine ? matchLine.trim().split(/\s+/).pop() : `${tvIp}:26101`;

  console.log(`\nInstalling ${path.basename(wgtPath)} to TV target "${targetName}"...`);
  const installed = runBin(tizenBin, ["install", "-n", path.basename(wgtPath), "-t", targetName], {
    cwd: DIST_DIR,
  });
  if (!installed) {
    console.error("[!] Install failed. Ensure your Samsung Distributor Certificate includes this TV's DUID (`npm run tv:duid`).");
    process.exit(1);
  }

  console.log(`\nLaunching ${cfg.appId} on TV "${targetName}"...`);
  runBin(tizenBin, ["run", "-p", cfg.appId, "-t", targetName]);
}

function prepareStoreRelease({ profile }) {
  console.log("=== Samsung Apps TV Seller Office — Pre-Flight & Release Check ===\n");
  const report = validateStoreBundle();
  for (const c of report.checks) {
    console.log(`${c.ok ? "✓" : "✗"} ${c.label}${c.detail ? `  (${c.detail})` : ""}`);
  }

  stageProductionApp();
  console.log(`\n✓ Clean production build staged at: ${path.relative(ROOT_DIR, STAGE_DIR)}`);

  const tizenBin = findTizenBinary("tizen");
  if (tizenBin) {
    console.log(`✓ Tizen CLI detected: ${tizenBin}`);
    buildWgt({ profile });
  } else {
    console.log("\nℹ Tizen CLI (`tizen`) is not yet in PATH / ~/tizen-studio.");
    console.log("  After installing Tizen SDK tools & creating your Samsung Certificate Profile, run:");
    console.log("  npm run build:wgt -- --profile <YourCertProfile>");
  }

  console.log("\n--- Next Step: Upload to Samsung Apps TV Seller Office ---");
  console.log("Samsung does not provide a public REST upload API; upload your signed `.wgt` + `store/` assets in the portal:");
  console.log("  Portal:      https://seller.samsungapps.com/tv  (Sign in with your Samsung / Google Developer account)");
  console.log("  Package:     dist/*.wgt");
  console.log("  Icons:       store/icons/ (512x423 PNG, 1920x1080 FG PNG, 1920x1080 BG PNG)");
  console.log("  Screenshots: store/screenshots/ (4× 1920x1080 JPG < 500 KB)");
  console.log("  Texts & QA:  store/metadata.md + store/privacy-policy.md");

  if (!report.ok) {
    process.exit(1);
  }
}

function openSellerOffice() {
  const url = "https://seller.samsungapps.com/tv";
  const opener = process.platform === "darwin" ? "open" : process.platform === "win32" ? "start" : "xdg-open";
  console.log(`Opening Samsung Apps TV Seller Office: ${url}`);
  spawnSync(opener, [url], { stdio: "inherit" });
}

if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  loadEnvFile();
  const localCfg = loadLocalConfig();
  const { command, positionals, flags } = parseCliArgs(process.argv);
  const tvIp = positionals[0] || flags.ip || process.env.TV_IP || localCfg.tvIp || "";
  const profile = flags.profile || process.env.TIZEN_CERT_PROFILE || localCfg.certProfile || "";

  switch (command) {
    case "stage":
      stageProductionApp();
      console.log(`✓ Production app staged at ${STAGE_DIR}`);
      break;
    case "build":
      if (!buildWgt({ profile })) process.exit(1);
      break;
    case "connect":
      if (!connectTv(tvIp)) process.exit(1);
      break;
    case "duid":
      if (!getTvDuid(tvIp)) process.exit(1);
      break;
    case "deploy":
      deployToTv({ tvIp, profile });
      break;
    case "store:prepare":
      prepareStoreRelease({ profile });
      break;
    case "store:open":
      openSellerOffice();
      break;
    default:
      console.log(`Usage: node runner/tizen-cli.mjs <command> [options]

Commands:
  stage                      Copy clean production files to dist/app/
  build [--profile NAME]     Build & sign dist/*.wgt via Tizen CLI
  connect <TV_IP>            Connect to Samsung Smart TV in Developer Mode via sdb
  duid [TV_IP]               Print TV DUID for Samsung Distributor Certificate
  deploy <TV_IP> [--profile] Build, sign, install, and launch directly on your Samsung TV
  store:prepare              Validate icons/screenshots/metadata/config.xml & stage release
  store:open                 Open Samsung Apps TV Seller Office in browser
`);
      break;
  }
}
