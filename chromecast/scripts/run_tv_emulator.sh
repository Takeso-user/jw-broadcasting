#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# run_tv_emulator.sh — Build, install & launch JW Video on Android TV / Google TV Emulator
# Usage: ./scripts/run_tv_emulator.sh [AVD Name] [--restart|-r] [--release] [--no-build]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
AVD_QUERY="${ANDROID_TV_AVD:-}"
DEFAULT_AVD_NAME="Chromecast_Google_TV"
RESTART_REQUESTED=false
BUILD_VARIANT="debug"
SKIP_BUILD=false

for arg in "$@"; do
    case "$arg" in
        --restart|-r|--force)
            RESTART_REQUESTED=true
            ;;
        --release)
            BUILD_VARIANT="release"
            ;;
        --no-build)
            SKIP_BUILD=true
            ;;
        -h|--help)
            echo "Usage: ./scripts/run_tv_emulator.sh [AVD Name] [--restart|-r] [--release] [--no-build]"
            echo "Default: boots Chromecast_Google_TV (or any Android TV AVD), builds debug APK, installs, and launches JW Video."
            exit 0
            ;;
        *)
            if [ -z "$AVD_QUERY" ]; then
                AVD_QUERY="$arg"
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
    export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
fi

echo -e "${CYAN}━━━ Launching JW Video on Android TV / Google TV Emulator ━━━${NC}"

if ! command -v adb &> /dev/null; then
    echo -e "${RED}✗ 'adb' not found in PATH.${NC}"
    exit 1
fi

adb start-server >/dev/null 2>&1 || true

is_tv_device() {
    local serial="$1"
    adb -s "$serial" shell pm list features 2>/dev/null | grep -q "android.software.leanback"
}

find_running_tv_emulator() {
    local serial
    for serial in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
        if is_tv_device "$serial"; then
            echo "$serial"
            return 0
        fi
    done
    return 1
}

if [ "$RESTART_REQUESTED" = true ]; then
    echo -e "${YELLOW}▶ Restart requested: stopping existing TV emulator instances...${NC}"
    while read -r E_DEV; do
        [ -n "$E_DEV" ] || continue
        if is_tv_device "$E_DEV"; then
            adb -s "$E_DEV" emu kill 2>/dev/null || true
        fi
    done < <(adb devices | awk '/^emulator-[0-9]+/{print $1}')
    sleep 2
fi

if ! pgrep -i -f "emulator|qemu" > /dev/null 2>&1; then
    find "$HOME/.android/avd" -name "*.lock" -delete 2>/dev/null || true
fi

RUNNING_EMULATOR=$(find_running_tv_emulator || true)

if [ -z "$RUNNING_EMULATOR" ]; then
    if ! command -v emulator &> /dev/null; then
        echo -e "${RED}✗ 'emulator' binary not found in PATH.${NC}"
        exit 1
    fi

    AVAILABLE_AVDS=$(emulator -list-avds || true)
    TARGET_AVD=""

    if [ -n "$AVD_QUERY" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -i "${AVD_QUERY}" | head -n 1 || true)
    fi
    if [ -z "$TARGET_AVD" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -E "^${DEFAULT_AVD_NAME}$" | head -n 1 || true)
    fi
    if [ -z "$TARGET_AVD" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -iE 'tv|chromecast|googletv|androidtv' | head -n 1 || true)
    fi

    if [ -z "$TARGET_AVD" ]; then
        echo -e "${YELLOW}▶ No Android TV AVD found. Creating ${DEFAULT_AVD_NAME} (Google TV API 34)...${NC}"
        if command -v android &> /dev/null && [ ! -d "${ANDROID_HOME}/system-images/android-34/google-tv/arm64-v8a" ]; then
            yes | android sdk install cmdline-tools/latest system-images/android-34/google-tv/arm64-v8a || true
        fi
        if command -v avdmanager &> /dev/null; then
            echo "no" | avdmanager create avd --force -n "$DEFAULT_AVD_NAME" -k "system-images;android-34;google-tv;arm64-v8a" -d tv_1080p
            TARGET_AVD="$DEFAULT_AVD_NAME"
            AVD_CFG="${HOME}/.android/avd/${DEFAULT_AVD_NAME}.avd/config.ini"
            if [ -f "$AVD_CFG" ]; then
                python3 - "$AVD_CFG" <<'PY'
import sys
from pathlib import Path
cfg = Path(sys.argv[1])
updates = {
    "hw.keyboard": "yes",
    "hw.dPad": "yes",
    "hw.ramSize": "2048M",
    "hw.gpu.enabled": "yes",
    "hw.gpu.mode": "auto",
    "hw.initialOrientation": "landscape",
}
seen = set()
out = []
for line in cfg.read_text().splitlines():
    k = line.split("=", 1)[0].strip()
    if k in updates:
        out.append(f"{k}={updates[k]}")
        seen.add(k)
    else:
        out.append(line)
for k, v in updates.items():
    if k not in seen:
        out.append(f"{k}={v}")
cfg.write_text("\n".join(out) + "\n")
PY
            fi
        else
            echo -e "${RED}✗ No Android TV AVD found and avdmanager is missing.${NC}"
            echo -e "Install cmdline-tools & Google TV image via:"
            echo -e "  android sdk install cmdline-tools/latest system-images/android-34/google-tv/arm64-v8a"
            exit 1
        fi
    fi

    echo -e "${YELLOW}▶ Starting Google TV / Android TV Emulator: ${BOLD}${TARGET_AVD}${NC}..."
    EXISTING_SERIALS="$(adb devices | awk '/^emulator-[0-9]+/{print $1}' | tr '\n' ' ')"
    nohup emulator -avd "$TARGET_AVD" -gpu auto > /tmp/chromecast_tv_emulator.log 2>&1 &

    echo -e "${CYAN}▶ Waiting for TV emulator to boot (first boot may take 1-2 minutes)...${NC}"
    BOOT_DEADLINE=$((SECONDS + 240))
    while [ "$SECONDS" -lt "$BOOT_DEADLINE" ]; do
        for S in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
            if is_tv_device "$S" && [ "$(adb -s "$S" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
                RUNNING_EMULATOR="$S"
                break
            fi
        done
        if [ -n "$RUNNING_EMULATOR" ]; then
            break
        fi
        # Also detect newly appeared TV emulator even if is_tv_device waits slightly after boot
        for S in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
            case " $EXISTING_SERIALS " in
                *" $S "*) ;;
                *)
                    if [ "$(adb -s "$S" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && is_tv_device "$S"; then
                        RUNNING_EMULATOR="$S"
                        break
                    fi
                    ;;
            esac
        done
        [ -n "$RUNNING_EMULATOR" ] && break
        sleep 2
    done

    if [ -z "$RUNNING_EMULATOR" ]; then
        echo -e "${RED}✗ Timed out waiting for TV emulator to boot. Check /tmp/chromecast_tv_emulator.log${NC}"
        exit 1
    fi
fi

echo -e "${GREEN}✓ Target TV Emulator:${NC} ${BOLD}${RUNNING_EMULATOR}${NC}"
# Refresh NTP clock after restoring stale AVD snapshots to avoid TLS "Chain validation failed"
adb -s "$RUNNING_EMULATOR" shell cmd network_time_update_service force_refresh >/dev/null 2>&1 || true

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

echo -e "${GREEN}✓ APK ready:${NC} ${APK_PATH}"
echo -e "${CYAN}▶ Installing APK on ${RUNNING_EMULATOR}...${NC}"
adb -s "$RUNNING_EMULATOR" install -r "$APK_PATH"

echo -e "${CYAN}▶ Launching ${PACKAGE_NAME}/${MAIN_ACTIVITY}...${NC}"
adb -s "$RUNNING_EMULATOR" shell am force-stop "$PACKAGE_NAME" || true
adb -s "$RUNNING_EMULATOR" shell am start -S -n "${PACKAGE_NAME}/${MAIN_ACTIVITY}"

if [ "$(uname)" = "Darwin" ]; then
    osascript -e 'tell application "System Events" to set frontmost of first process whose name contains "qemu" or name contains "emulator" to true' 2>/dev/null || true
fi

echo -e "${GREEN}✓ JW Video launched on Android TV Emulator (${RUNNING_EMULATOR})!${NC}"
echo -e "  Remote shortcuts: Arrow Keys = D-Pad | Enter = Select | Esc = Back"
