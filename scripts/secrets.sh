#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# scripts/secrets.sh — macOS Keychain Secret Vault for JW Video (Chromecast)
#
# All secrets (passwords, binary upload keystore, Google Play service account)
# are stored encrypted in the macOS Login Keychain under service:
#   pl.sergiuszmalcew.jwvideo
#
# For GOOGLE_PLAY_SERVICE_ACCOUNT_B64, automatically falls back to the shared
# Google Play publisher account in Keychain service `pl.sergiuszmalcew.biblereader`
# if not yet stored under `pl.sergiuszmalcew.jwvideo`.
#
# Binary and multi-line files are stored as single-line Base64 (*_B64).
#
# Usage:
#   ./scripts/secrets.sh status                  # Check which secrets exist in Keychain
#   ./scripts/secrets.sh import-local            # Import local secrets into Keychain
#   ./scripts/secrets.sh cleanup-local           # Safely remove local plaintext files (after verifying Keychain)
#   ./scripts/secrets.sh get <KEY>               # Read a plaintext secret from Keychain
#   ./scripts/secrets.sh get-file <KEY> <DEST>   # Decode a *_B64 secret to file (chmod 600)
#   ./scripts/secrets.sh set <KEY> <VALUE>       # Add/update a plaintext secret
#   ./scripts/secrets.sh set-file <KEY> <SRC>    # Base64-encode & store a file in Keychain
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SERVICE="pl.sergiuszmalcew.jwvideo"
SHARED_PLAY_SERVICE="pl.sergiuszmalcew.biblereader"
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

ALL_KEYS=(
    "ANDROID_KEYSTORE_PASSWORD"
    "ANDROID_KEY_ALIAS"
    "ANDROID_KEY_PASSWORD"
    "ANDROID_UPLOAD_KEYSTORE_B64"
    "GOOGLE_PLAY_SERVICE_ACCOUNT_B64"
)

keychain_has() {
    local key="$1"
    if security find-generic-password -s "$SERVICE" -a "$key" >/dev/null 2>&1; then
        return 0
    fi
    if [ "$key" = "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" ] && \
       security find-generic-password -s "$SHARED_PLAY_SERVICE" -a "$key" >/dev/null 2>&1; then
        return 0
    fi
    return 1
}

keychain_get() {
    local key="$1"
    local val
    val="$(security find-generic-password -s "$SERVICE" -a "$key" -w 2>/dev/null || true)"
    if [ -z "$val" ] && [ "$key" = "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" ]; then
        val="$(security find-generic-password -s "$SHARED_PLAY_SERVICE" -a "$key" -w 2>/dev/null || true)"
    fi
    [ -n "$val" ] || return 1
    printf '%s' "$val"
}

keychain_set() {
    local key="$1"
    local val="$2"
    if [ -z "$val" ]; then
        echo "✗ Refusing to store empty value for $key" >&2
        return 1
    fi
    security add-generic-password -U -s "$SERVICE" -a "$key" -w "$val" >/dev/null
}

keychain_set_file() {
    local key="$1"
    local src="$2"
    if [ ! -f "$src" ]; then
        echo "✗ File not found: $src" >&2
        return 1
    fi
    local b64
    b64="$(base64 < "$src" | tr -d '\r\n')"
    keychain_set "$key" "$b64"
}

keychain_get_file() {
    local key="$1"
    local dest="$2"
    local b64
    b64="$(keychain_get "$key" || true)"
    if [ -z "$b64" ]; then
        echo "✗ Secret $key not found in macOS Keychain ($SERVICE)" >&2
        return 1
    fi
    mkdir -p "$(dirname "$dest")"
    printf '%s' "$b64" | base64 -d > "$dest"
    chmod 600 "$dest"
}

read_prop() {
    local file="$1"
    local prop_key="$2"
    [ -f "$file" ] || return 0
    python3 - "$file" "$prop_key" <<'PY'
import sys
path, target = sys.argv[1], sys.argv[2]
with open(path, "r", encoding="utf-8") as f:
    for line in f:
        s = line.strip()
        if not s or s.startswith("#") or "=" not in s:
            continue
        k, v = s.split("=", 1)
        if k.strip() == target:
            print(v.strip().strip('"').strip("'"))
            break
PY
}

verify_file_roundtrip() {
    local key="$1"
    local orig="$2"
    local tmp
    tmp="$(mktemp)"
    keychain_get_file "$key" "$tmp"
    local h1 h2
    h1="$(shasum -a 256 "$orig" | awk '{print $1}')"
    h2="$(shasum -a 256 "$tmp" | awk '{print $1}')"
    rm -f "$tmp"
    if [ "$h1" != "$h2" ]; then
        echo "✗ Checksum mismatch for $key!" >&2
        return 1
    fi
}

cmd_status() {
    echo "🔐 macOS Keychain Vault ($SERVICE)"
    echo "─────────────────────────────────────────────────────────"
    local missing=0
    for key in "${ALL_KEYS[@]}"; do
        if security find-generic-password -s "$SERVICE" -a "$key" >/dev/null 2>&1; then
            printf "  ✓ %-34s stored (%s)\n" "$key" "$SERVICE"
        elif [ "$key" = "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" ] && \
             security find-generic-password -s "$SHARED_PLAY_SERVICE" -a "$key" >/dev/null 2>&1; then
            printf "  ✓ %-34s stored (shared: %s)\n" "$key" "$SHARED_PLAY_SERVICE"
        else
            printf "  ✗ %-34s MISSING\n" "$key"
            missing=$((missing + 1))
        fi
    done
    echo "─────────────────────────────────────────────────────────"
    if [ "$missing" -eq 0 ]; then
        echo "✅ All ${#ALL_KEYS[@]} secrets are safely available in macOS Keychain."
    else
        echo "⚠️  $missing secret(s) missing."
        return 1
    fi
}

cmd_import_local() {
    echo "🔐 Importing local secrets into macOS Keychain ($SERVICE)..."

    # 1. Android Keystore properties & JKS
    local ks_props="${REPO_ROOT}/chromecast/keystore.properties"
    if [ -f "$ks_props" ]; then
        local store_pw key_alias key_pw
        store_pw="$(read_prop "$ks_props" "storePassword")"
        key_alias="$(read_prop "$ks_props" "keyAlias")"
        key_pw="$(read_prop "$ks_props" "keyPassword")"
        [ -n "$store_pw" ] && keychain_set "ANDROID_KEYSTORE_PASSWORD" "$store_pw" && echo "  ✓ Imported ANDROID_KEYSTORE_PASSWORD"
        [ -n "$key_alias" ] && keychain_set "ANDROID_KEY_ALIAS" "$key_alias" && echo "  ✓ Imported ANDROID_KEY_ALIAS"
        [ -n "$key_pw" ] && keychain_set "ANDROID_KEY_PASSWORD" "$key_pw" && echo "  ✓ Imported ANDROID_KEY_PASSWORD"
    fi

    local jks_file="${REPO_ROOT}/chromecast/keystore/upload-keystore.jks"
    if [ -f "$jks_file" ]; then
        keychain_set_file "ANDROID_UPLOAD_KEYSTORE_B64" "$jks_file"
        verify_file_roundtrip "ANDROID_UPLOAD_KEYSTORE_B64" "$jks_file"
        echo "  ✓ Imported & verified ANDROID_UPLOAD_KEYSTORE_B64 (SHA-256 match)"
    fi

    # 2. Google Play Service Account JSON (local file or copy from shared Keychain)
    local gp_json=""
    for cand in \
        "${REPO_ROOT}/chromecast/keystore/play-service-account.json" \
        "${REPO_ROOT}/chromecast/play-service-account.json" \
        "${REPO_ROOT}/chromecast/keystore/gen-lang-client-0868006898-56d0fc5109ef.json"; do
        if [ -f "$cand" ]; then
            gp_json="$cand"
            break
        fi
    done
    if [ -n "$gp_json" ]; then
        keychain_set_file "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" "$gp_json"
        verify_file_roundtrip "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" "$gp_json"
        echo "  ✓ Imported & verified GOOGLE_PLAY_SERVICE_ACCOUNT_B64 (SHA-256 match)"
    else
        local shared_b64
        shared_b64="$(security find-generic-password -s "$SHARED_PLAY_SERVICE" -a "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" -w 2>/dev/null || true)"
        if [ -n "$shared_b64" ]; then
            keychain_set "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" "$shared_b64"
            echo "  ✓ Copied GOOGLE_PLAY_SERVICE_ACCOUNT_B64 from shared Keychain ($SHARED_PLAY_SERVICE)"
        fi
    fi

    echo ""
    cmd_status
}

cmd_cleanup_local() {
    if ! cmd_status >/dev/null 2>&1; then
        echo "✗ Aborting cleanup: not all secrets are stored in macOS Keychain!" >&2
        cmd_status || true
        return 1
    fi

    local targets=(
        "${REPO_ROOT}/chromecast/keystore.properties"
        "${REPO_ROOT}/chromecast/keystore/upload-keystore.jks"
        "${REPO_ROOT}/chromecast/keystore/play-service-account.json"
        "${REPO_ROOT}/chromecast/play-service-account.json"
    )

    local removed=0
    for f in "${targets[@]}"; do
        if [ -f "$f" ]; then
            rm -f "$f"
            echo "  🗑 Removed plaintext file: ${f#${REPO_ROOT}/}"
            removed=$((removed + 1))
        fi
    done

    rmdir "${REPO_ROOT}/chromecast/keystore" 2>/dev/null || true
    echo "✅ Cleanup complete ($removed plaintext file(s) removed; all secrets live safely in macOS Keychain)."
}

CMD="${1:-status}"
case "$CMD" in
    status)
        cmd_status
        ;;
    import-local)
        cmd_import_local
        ;;
    cleanup-local)
        cmd_cleanup_local
        ;;
    get)
        [ $# -ge 2 ] || { echo "Usage: $0 get <KEY>" >&2; exit 1; }
        keychain_get "$2"
        ;;
    get-file)
        [ $# -ge 3 ] || { echo "Usage: $0 get-file <KEY> <DEST_PATH>" >&2; exit 1; }
        keychain_get_file "$2" "$3"
        ;;
    set)
        [ $# -ge 3 ] || { echo "Usage: $0 set <KEY> <VALUE>" >&2; exit 1; }
        keychain_set "$2" "$3"
        echo "✓ Saved $2 to macOS Keychain."
        ;;
    set-file)
        [ $# -ge 3 ] || { echo "Usage: $0 set-file <KEY> <SRC_PATH>" >&2; exit 1; }
        keychain_set_file "$2" "$3"
        echo "✓ Saved $2 (base64) to macOS Keychain."
        ;;
    *)
        echo "Usage: $0 {status|import-local|cleanup-local|get|get-file|set|set-file}" >&2
        exit 1
        ;;
esac
