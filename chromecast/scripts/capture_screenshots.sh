#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# capture_screenshots.sh — Capture phone screenshots from Android Emulator
# and sync them into Google Play listings directories (if bootstrapped)
# Usage: ./scripts/capture_screenshots.sh [serial]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SHOTS_DIR="${PROJECT_DIR}/store/screenshots-phone"
PLAY_LISTINGS_DIR="${PROJECT_DIR}/app/src/main/play/listings"
PACKAGE_NAME="${JW_PACKAGE_NAME:-pl.sergiuszmalcew.jwvideo.debug}"
MAIN_ACTIVITY="pl.sergiuszmalcew.jwvideo.MainActivity"
SERIAL="${1:-}"

GREEN='\033[0;32m'
CYAN='\033[0;36m'
YELLOW='\033[0;33m'
RED='\033[0;31m'
NC='\033[0m'

if [ -z "${ANDROID_HOME:-}" ]; then
    for SDK_CANDIDATE in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "$HOME/.android-sdk" "/opt/android-sdk"; do
        if [ -d "$SDK_CANDIDATE" ]; then
            export ANDROID_HOME="$SDK_CANDIDATE"
            break
        fi
    done
fi
if [ -n "${ANDROID_HOME:-}" ]; then
    export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
fi

if [ -z "$SERIAL" ]; then
    for S in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
        if ! adb -s "$S" shell pm list features 2>/dev/null | grep -q "android.software.leanback"; then
            SERIAL="$S"
            break
        fi
    done
fi

if [ -z "$SERIAL" ]; then
    echo -e "${YELLOW}▶ No running phone emulator found. Launching via run_emulator.sh phone...${NC}"
    bash "${PROJECT_DIR}/scripts/run_emulator.sh" phone
    for S in $(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
        if ! adb -s "$S" shell pm list features 2>/dev/null | grep -q "android.software.leanback"; then
            SERIAL="$S"
            break
        fi
    done
fi

if [ -z "$SERIAL" ]; then
    echo -e "${RED}✗ Could not find a running phone emulator.${NC}"
    exit 1
fi

mkdir -p "$SHOTS_DIR"

WM_SIZE=$(adb -s "$SERIAL" shell wm size | tail -n 1 | grep -oE '[0-9]+x[0-9]+' || echo "1080x2400")
WIDTH="${WM_SIZE%x*}"
HEIGHT="${WM_SIZE#*x}"

capture() {
    local file="$1"
    adb -s "$SERIAL" exec-out screencap -p > "${SHOTS_DIR}/${file}"
    echo -e "${GREEN}✓ Saved${NC} ${SHOTS_DIR}/${file}"
}

echo -e "${CYAN}━━━ Capturing Phone Screenshots from ${SERIAL} (${WIDTH}x${HEIGHT}) ━━━${NC}"

# Reset app cleanly to Home screen
adb -s "$SERIAL" shell am start -S -n "${PACKAGE_NAME}/${MAIN_ACTIVITY}" >/dev/null
sleep 8
capture "01-home.png"

# Navigate to Latest Videos tab (middle bottom-nav item)
TAB_Y=$((HEIGHT - 120))
adb -s "$SERIAL" shell input tap $((WIDTH / 2)) "$TAB_Y"
sleep 4
capture "02-latest-grid.png"

# Open Language selector modal (🌐 chip at top-right)
LANG_X=$((WIDTH - 120))
LANG_Y=180
adb -s "$SERIAL" shell input tap "$LANG_X" "$LANG_Y"
sleep 2
capture "03-languages.png"

# Dismiss language modal and open first video in grid
adb -s "$SERIAL" shell input keyevent KEYCODE_BACK
sleep 1
CARD_X=$((WIDTH / 4))
CARD_Y=$((HEIGHT / 2))
adb -s "$SERIAL" shell input tap "$CARD_X" "$CARD_Y"
sleep 5
# Tap center once to ensure HUD is visible
adb -s "$SERIAL" shell input tap $((WIDTH / 2)) $((HEIGHT / 2))
sleep 1
capture "04-player.png"

# Sync into Google Play listings directories if present
if [ -d "$PLAY_LISTINGS_DIR" ]; then
    for LOCALE_DIR in "$PLAY_LISTINGS_DIR"/*; do
        [ -d "$LOCALE_DIR" ] || continue
        DEST="${LOCALE_DIR}/graphics/phone-screenshots"
        mkdir -p "$DEST"
        cp "${SHOTS_DIR}/01-home.png" "${DEST}/1.png"
        cp "${SHOTS_DIR}/02-latest-grid.png" "${DEST}/2.png"
        cp "${SHOTS_DIR}/03-languages.png" "${DEST}/3.png"
        cp "${SHOTS_DIR}/04-player.png" "${DEST}/4.png"
        echo -e "${GREEN}✓ Synced phone screenshots into${NC} ${DEST}"
    done
fi

echo -e "${GREEN}━━━ Done! 4 screenshots captured in ${SHOTS_DIR} ━━━${NC}"
