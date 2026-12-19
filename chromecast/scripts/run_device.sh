#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# run_device.sh — Build, install & launch JW Video on physical Android Device
# Usage: ./scripts/run_device.sh [Device Serial] [--release] [--no-build]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
DEVICE_ARG=""
BUILD_VARIANT="debug"
SKIP_BUILD=false

for arg in "$@"; do
    case "$arg" in
        --release)
            BUILD_VARIANT="release"
            ;;
        --no-build)
            SKIP_BUILD=true
            ;;
        -h|--help)
            echo "Usage: ./scripts/run_device.sh [Device Serial] [--release] [--no-build]"
            echo "Default: detects first connected physical Android device, builds debug APK, installs, and launches JW Video."
            exit 0
            ;;
        *)
            if [ -z "$DEVICE_ARG" ]; then
                DEVICE_ARG="$arg"
            fi
            ;;
    esac
done

if [ "$BUILD_VARIANT" = "release" ]; then
    PACKAGE_NAME="pl.sergiuszmalcew.jwvideo"
else
    PACKAGE_NAME="pl.sergiuszmalcew.jwvideo.debug"
fi
MAIN_ACTIVITY="pl.sergiuszmalcew.jwvideo.MainActivity"

GREEN='\033[0;32m'
CYAN='\033[0;36m'
YELLOW='\033[0;33m'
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

if [ -n "${ANDROID_HOME:-}" ]; then
    export PATH="$ANDROID_HOME/platform-tools:$PATH"
fi

echo -e "${CYAN}━━━ Deploying JW Video to Physical Android Device ━━━${NC}"

if ! command -v adb &> /dev/null; then
    echo -e "${RED}✗ 'adb' not found in PATH.${NC}"
    exit 1
fi

if [ -n "$DEVICE_ARG" ]; then
    TARGET_DEVICE="$DEVICE_ARG"
else
    TARGET_DEVICE=$(adb devices | grep -E '^[A-Za-z0-9._:-]+[[:space:]]+device$' | grep -v '^emulator-' | awk '{print $1}' | head -n 1 || true)
fi

if [ -z "$TARGET_DEVICE" ]; then
    echo -e "${RED}✗ No connected physical Android device found.${NC}"
    echo -e "${YELLOW}Please ensure USB/Wireless Debugging is enabled and trusted.${NC}"
    adb devices -l || true
    exit 1
fi

echo -e "${GREEN}✓ Target Device:${NC} ${BOLD}${TARGET_DEVICE}${NC}"

cd "$PROJECT_DIR"
if [ "$SKIP_BUILD" = false ]; then
    if [ "$BUILD_VARIANT" = "release" ]; then
        echo -e "${CYAN}▶ Building Release APK...${NC}"
        ./gradlew assembleRelease
        APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/release/app-release.apk"
    else
        echo -e "${CYAN}▶ Building Debug APK...${NC}"
        ./gradlew assembleDebug
        APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/debug/app-debug.apk"
    fi
else
    if [ "$BUILD_VARIANT" = "release" ]; then
        APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/release/app-release.apk"
    else
        APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/debug/app-debug.apk"
    fi
fi

if [ ! -f "$APK_PATH" ]; then
    echo -e "${RED}✗ APK not found at ${APK_PATH}${NC}"
    exit 1
fi

echo -e "${CYAN}▶ Installing APK on ${TARGET_DEVICE}...${NC}"
adb -s "$TARGET_DEVICE" install -r "$APK_PATH"

echo -e "${CYAN}▶ Launching ${PACKAGE_NAME}/${MAIN_ACTIVITY}...${NC}"
adb -s "$TARGET_DEVICE" shell am force-stop "$PACKAGE_NAME" || true
adb -s "$TARGET_DEVICE" shell am start -S -n "${PACKAGE_NAME}/${MAIN_ACTIVITY}"

echo -e "${GREEN}✓ JW Video launched on ${TARGET_DEVICE} successfully!${NC}"
