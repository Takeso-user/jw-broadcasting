#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# build_apk.sh — Build APK / AAB for JW Video Chromecast & copy to dist/
# Usage: ./scripts/build_apk.sh [debug | release | bundle]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
VARIANT_INPUT="${1:-debug}"
VARIANT_LC=$(printf '%s' "$VARIANT_INPUT" | tr '[:upper:]' '[:lower:]')

GREEN='\033[0;32m'
CYAN='\033[0;36m'
RED='\033[0;31m'
BOLD='\033[1m'
NC='\033[0m'

for BREW_CANDIDATE in "/opt/homebrew/bin/brew" "/usr/local/bin/brew" "/home/linuxbrew/.linuxbrew/bin/brew" "$HOME/.linuxbrew/bin/brew"; do
    if [ -x "$BREW_CANDIDATE" ]; then
        eval "$("$BREW_CANDIDATE" shellenv)"
        break
    fi
done

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
    for JAVA_CANDIDATE in \
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
        "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
        "/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home" \
        "/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home" \
        "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
        "/usr/lib/jvm/java-21-openjdk-amd64" \
        "/usr/lib/jvm/java-17-openjdk-amd64"; do
        if [ -x "${JAVA_CANDIDATE}/bin/java" ]; then
            export JAVA_HOME="$JAVA_CANDIDATE"
            export PATH="$JAVA_HOME/bin:$PATH"
            break
        fi
    done
fi

if [ -z "${ANDROID_HOME:-}" ]; then
    for SDK_CANDIDATE in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "$HOME/.android-sdk" "/opt/android-sdk"; do
        if [ -d "$SDK_CANDIDATE" ]; then
            export ANDROID_HOME="$SDK_CANDIDATE"
            break
        fi
    done
fi

DIST_DIR="${PROJECT_DIR}/dist"
mkdir -p "$DIST_DIR"

cd "$PROJECT_DIR"

if [ "$VARIANT_LC" = "release" ] || [ "$VARIANT_LC" = "bundle" ] || [ "$VARIANT_LC" = "aab" ] || [ "$VARIANT_LC" = "play" ]; then
    SECRETS_SCRIPT="${PROJECT_DIR}/../scripts/secrets.sh"
    SECRETS_TMPDIR=""
    cleanup_secrets() {
        if [ -n "${SECRETS_TMPDIR}" ] && [ -d "${SECRETS_TMPDIR}" ]; then
            rm -rf "${SECRETS_TMPDIR}"
        fi
    }
    trap cleanup_secrets EXIT

    if [ -z "${ANDROID_KEYSTORE_PATH:-}" ] && [ ! -f "${PROJECT_DIR}/keystore/upload-keystore.jks" ] && [ -x "$SECRETS_SCRIPT" ]; then
        SECRETS_TMPDIR="$(mktemp -d)"
        chmod 700 "$SECRETS_TMPDIR"
        if "$SECRETS_SCRIPT" get-file "ANDROID_UPLOAD_KEYSTORE_B64" "${SECRETS_TMPDIR}/upload-keystore.jks" 2>/dev/null; then
            export ANDROID_KEYSTORE_PATH="${SECRETS_TMPDIR}/upload-keystore.jks"
            export ANDROID_KEYSTORE_PASSWORD="$("$SECRETS_SCRIPT" get ANDROID_KEYSTORE_PASSWORD 2>/dev/null || true)"
            export ANDROID_KEY_ALIAS="$("$SECRETS_SCRIPT" get ANDROID_KEY_ALIAS 2>/dev/null || true)"
            export ANDROID_KEY_PASSWORD="$("$SECRETS_SCRIPT" get ANDROID_KEY_PASSWORD 2>/dev/null || true)"
        fi
    fi

    echo -e "${CYAN}━━━ Building Google Play Release Bundle (AAB) & Signed APK ━━━${NC}"
    ./gradlew bundleRelease assembleRelease

    AAB_PATH="${PROJECT_DIR}/app/build/outputs/bundle/release/app-release.aab"
    APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/release/app-release.apk"
    if [ ! -f "$APK_PATH" ]; then
        APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/release/app-release-unsigned.apk"
    fi

    if [ ! -f "$AAB_PATH" ]; then
        echo -e "${RED}✗ Build failed: AAB not found at ${AAB_PATH}${NC}"
        exit 1
    fi
    if [ ! -f "$APK_PATH" ]; then
        echo -e "${RED}✗ Build failed: APK not found at ${APK_PATH}${NC}"
        exit 1
    fi

    DIST_AAB="${DIST_DIR}/JWVideo-release.aab"
    DIST_APK="${DIST_DIR}/JWVideo-release.apk"

    cp -f "$AAB_PATH" "$DIST_AAB"
    cp -f "$APK_PATH" "$DIST_APK"

    AAB_SIZE=$(du -h "$DIST_AAB" | awk '{print $1}')
    APK_SIZE=$(du -h "$DIST_APK" | awk '{print $1}')
    echo -e "${GREEN}✓ Google Play Release artifacts built successfully:${NC}"
    echo -e "  • ${BOLD}AAB (Google Play):${NC} ${DIST_AAB} (${AAB_SIZE})"
    echo -e "  • ${BOLD}APK (Signed):${NC}      ${DIST_APK} (${APK_SIZE})"
else
    VARIANT_LC="debug"
    echo -e "${CYAN}━━━ Building Android TV APK (${VARIANT_LC}) ━━━${NC}"
    ./gradlew assembleDebug

    APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/debug/app-debug.apk"
    if [ ! -f "$APK_PATH" ]; then
        echo -e "${RED}✗ Build failed: APK not found in app/build/outputs/apk/debug/${NC}"
        exit 1
    fi

    DIST_APK="${DIST_DIR}/JWVideo-debug.apk"
    cp -f "$APK_PATH" "$DIST_APK"

    APK_SIZE=$(du -h "$DIST_APK" | awk '{print $1}')
    echo -e "${GREEN}✓ APK built successfully (${APK_SIZE}):${NC}"
    echo -e "  • ${BOLD}${DIST_APK}${NC}"
    echo -e "  • ${APK_PATH}"
fi
