#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# run_emulator.sh — Build, install & launch JW Video on Android Emulator
# Usage: ./scripts/run_emulator.sh [phone|tablet|tv|AVD_Name] [--restart|-r] [--release] [--no-build]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
AVD_QUERY="${ANDROID_AVD:-phone}"
AVD_QUERY_SET=false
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
            echo "Usage: ./scripts/run_emulator.sh [phone|tablet|tv|AVD_Name] [--restart|-r] [--release] [--no-build]"
            echo "Default: boots phone AVD (e.g. Medium_Phone_API_37.0), builds debug APK, installs, and launches JW Video."
            exit 0
            ;;
        *)
            if [ "$AVD_QUERY_SET" = false ]; then
                AVD_QUERY="$arg"
                AVD_QUERY_SET=true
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

# Resolve Brew, Java & Android SDK paths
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

# Lowercase via tr for macOS bash 3.2 compatibility
AVD_QUERY_LC=$(printf '%s' "$AVD_QUERY" | tr '[:upper:]' '[:lower:]')

echo -e "${CYAN}━━━ Launching JW Video on Android Emulator (${AVD_QUERY}) ━━━${NC}"

if ! command -v adb &> /dev/null; then
    echo -e "${RED}✗ 'adb' not found in PATH.${NC}"
    echo -e "${YELLOW}Please ensure Android SDK Platform-Tools & Emulator are installed under ~/Library/Android/sdk.${NC}"
    exit 1
fi

adb start-server >/dev/null 2>&1 || true

is_tv_device() {
    local serial="$1"
    adb -s "$serial" shell pm list features 2>/dev/null | grep -q "android.software.leanback"
}

get_avd_name() {
    local serial="$1"
    adb -s "$serial" emu avd name 2>/dev/null | head -n 1 | tr -d '\r' || true
}

matches_requested_device() {
    local serial="$1"
    local avd_name
    avd_name=$(get_avd_name "$serial")
    local avd_name_lc
    avd_name_lc=$(printf '%s' "$avd_name" | tr '[:upper:]' '[:lower:]')

    if [ "$AVD_QUERY_LC" = "tv" ] || [ "$AVD_QUERY_LC" = "chromecast" ] || [ "$AVD_QUERY_LC" = "googletv" ]; then
        is_tv_device "$serial"
        return $?
    elif [ "$AVD_QUERY_LC" = "tablet" ]; then
        if is_tv_device "$serial"; then
            return 1
        fi
        printf '%s' "$avd_name_lc" | grep -qE 'tablet|fold|pixel_c|nexus_9|nexus_10'
        return $?
    elif [ "$AVD_QUERY_LC" = "phone" ]; then
        if is_tv_device "$serial"; then
            return 1
        fi
        if [ -n "$avd_name_lc" ] && printf '%s' "$avd_name_lc" | grep -qE 'tablet|fold|pixel_c|nexus_9|nexus_10'; then
            return 1
        fi
        return 0
    else
        printf '%s' "$avd_name_lc" | grep -qF "$AVD_QUERY_LC"
        return $?
    fi
}

find_matching_running_emulator() {
    local serial
    for serial in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
        if matches_requested_device "$serial"; then
            echo "$serial"
            return 0
        fi
    done
    return 1
}

if [ "$RESTART_REQUESTED" = true ]; then
    echo -e "${YELLOW}▶ Restart requested: stopping matching emulator instances...${NC}"
    while read -r E_DEV; do
        [ -n "$E_DEV" ] || continue
        if matches_requested_device "$E_DEV"; then
            adb -s "$E_DEV" emu kill 2>/dev/null || true
        fi
    done < <(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}')
    sleep 2
fi

# Clean stale lock files only if no emulator/qemu process is running
if ! pgrep -i -f "emulator|qemu" > /dev/null 2>&1; then
    find "$HOME/.android/avd" -name "*.lock" -delete 2>/dev/null || true
fi

RUNNING_EMULATOR=$(find_matching_running_emulator || true)

if [ -z "$RUNNING_EMULATOR" ]; then
    if ! command -v emulator &> /dev/null; then
        echo -e "${RED}✗ No matching running emulator found and 'emulator' binary is not in PATH.${NC}"
        exit 1
    fi

    AVAILABLE_AVDS=$(emulator -list-avds || true)
    if [ -z "$AVAILABLE_AVDS" ]; then
        echo -e "${RED}✗ No Android Virtual Devices (AVDs) configured.${NC}"
        echo -e "Create one in Android Studio (Device Manager) or via avdmanager."
        exit 1
    fi

    TARGET_AVD=""
    if [ "$AVD_QUERY_LC" = "tv" ] || [ "$AVD_QUERY_LC" = "chromecast" ] || [ "$AVD_QUERY_LC" = "googletv" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -iE 'tv|chromecast|googletv|androidtv' | head -n 1 || true)
    elif [ "$AVD_QUERY_LC" = "tablet" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -iE 'tablet|fold|pixel_c|nexus_9|nexus_10' | head -n 1 || true)
    elif [ "$AVD_QUERY_LC" = "phone" ]; then
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -viE 'tv|chromecast|tablet|fold|pixel_c|nexus_9|nexus_10' | head -n 1 || true)
    else
        TARGET_AVD=$(echo "$AVAILABLE_AVDS" | grep -i "$AVD_QUERY" | head -n 1 || true)
    fi

    if [ -z "$TARGET_AVD" ]; then
        echo -e "${YELLOW}⚠️ No exact AVD match for '${AVD_QUERY}'. Available AVDs:${NC}"
        echo "$AVAILABLE_AVDS"
        exit 1
    fi

    echo -e "${YELLOW}▶ Starting Emulator AVD: ${BOLD}${TARGET_AVD}${NC}..."
    EXISTING_SERIALS="$(adb devices | awk '/^emulator-[0-9]+/{print $1}' | tr '\n' ' ')"
    nohup emulator -avd "$TARGET_AVD" -gpu auto > /tmp/jwvideo_emulator.log 2>&1 &

    echo -e "${CYAN}▶ Waiting for emulator to boot...${NC}"
    BOOT_DEADLINE=$((SECONDS + 240))
    while [ "$SECONDS" -lt "$BOOT_DEADLINE" ]; do
        for S in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
            case " $EXISTING_SERIALS " in
                *" $S "*) ;;
                *)
                    if [ "$(adb -s "$S" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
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
        echo -e "${RED}✗ Timed out waiting for emulator to boot. Check /tmp/jwvideo_emulator.log${NC}"
        exit 1
    fi
fi

echo -e "${GREEN}✓ Target Emulator:${NC} ${BOLD}${RUNNING_EMULATOR}${NC}"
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
    echo -e "${RED}✗ Build failed: APK not found at ${APK_PATH}${NC}"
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

echo -e "${GREEN}✓ JW Video launched on ${RUNNING_EMULATOR} successfully!${NC}"
