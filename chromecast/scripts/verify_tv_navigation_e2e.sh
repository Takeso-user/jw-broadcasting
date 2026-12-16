#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# verify_tv_navigation_e2e.sh — Exhaustive live D-Pad navigation E2E test on Android TV Emulator
# Requires a booted Android TV emulator (starts/attaches via run_tv_emulator.sh --no-build)
# Usage: ./scripts/verify_tv_navigation_e2e.sh
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
if [ ! -x "$ADB" ]; then
    ADB="$(command -v adb || true)"
fi
[ -x "$ADB" ] || { echo "✗ adb not found"; exit 1; }

find_tv_serial() {
    local s
    for s in $("$ADB" devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do
        if "$ADB" -s "$s" shell pm list features 2>/dev/null | grep -q "android.software.leanback"; then
            echo "$s"
            return 0
        fi
    done
    return 1
}

SERIAL="$(find_tv_serial || true)"
if [ -z "$SERIAL" ]; then
    echo "✗ No running Android TV emulator found. Start it first with ./scripts/run_tv_emulator.sh"
    exit 1
fi

PASS_COUNT=0
FAIL_COUNT=0

get_focused_info() {
    "$ADB" -s "$SERIAL" shell uiautomator dump /sdcard/e2e_wd.xml >/dev/null 2>&1
    "$ADB" -s "$SERIAL" shell cat /sdcard/e2e_wd.xml | python3 -c '
import sys, xml.etree.ElementTree as ET
root = ET.fromstring(sys.stdin.read())
for el in root.iter("node"):
    if el.attrib.get("focused") == "true":
        texts = [c.attrib.get("text", "") for c in el.iter("node") if c.attrib.get("text")]
        print(el.attrib.get("bounds", "") + "|" + " || ".join(texts))
        sys.exit(0)
print("NONE|")
'
}

press_key() {
    local code="$1"
    local pause="${2:-0.35}"
    "$ADB" -s "$SERIAL" shell input keyevent "$code"
    sleep "$pause"
}

assert_focus_contains() {
    local step="$1"
    local pattern="$2"
    local info
    info="$(get_focused_info)"
    if python3 - "$info" "$pattern" <<'PY'
import re, sys
info, pattern = sys.argv[1], sys.argv[2]
sys.exit(0 if re.search(pattern, info) else 1)
PY
    then
        echo "  ✓ [$step] focused: $info"
        PASS_COUNT=$((PASS_COUNT + 1))
    else
        echo "  ✗ [$step] expected /$pattern/, got: $info"
        FAIL_COUNT=$((FAIL_COUNT + 1))
    fi
}

echo "━━━ Live Android TV D-Pad Navigation E2E ($SERIAL) ━━━"

# Fresh start on MainActivity (debug)
"$ADB" -s "$SERIAL" shell am force-stop pl.sergiuszmalcew.jwvideo.debug
"$ADB" -s "$SERIAL" shell am start -S -n pl.sergiuszmalcew.jwvideo.debug/pl.sergiuszmalcew.jwvideo.MainActivity >/dev/null
sleep 3

echo "▶ 1. Home Screen traversal (TopBar + Hero + Latest + Categories Grid)"
assert_focus_contains "home.initial_hero" "Смотреть"
press_key 22; assert_focus_contains "home.hero_secondary" "Начать просмотр"
press_key 21; assert_focus_contains "home.hero_primary_back" "Смотреть"
press_key 19; assert_focus_contains "home.topbar_land" "Главная|Новые видео|Категории"

# Walk across TopBar from leftmost item to rightmost item
for _ in 1 2 3; do press_key 21 0.2; done
assert_focus_contains "topbar.left_edge_home" "Главная"
press_key 22 0.25; assert_focus_contains "topbar.latest" "Новые видео"
press_key 22 0.25; assert_focus_contains "topbar.categories" "Категории"
press_key 22 0.25; assert_focus_contains "topbar.quality_across_gap" "HD"
press_key 22 0.25; assert_focus_contains "topbar.language" "Русский|English|Українська"

# Click Categories tab on TopBar
press_key 21 0.25; press_key 21 0.25
assert_focus_contains "topbar.back_on_categories" "Категории"
press_key 66 0.8
assert_focus_contains "home.jumped_to_categories" "JW Broadcasting"

# Navigate to "Наша организация" (Row 1, Col 3)
press_key 20 0.35
press_key 22 0.25; press_key 22 0.25; press_key 22 0.25
assert_focus_contains "home.category_nasha_org" "Наша организация"
press_key 66 2.5

echo "▶ 2. Container Category (Наша организация) — All buttons, TopBar, & Scrolled Rail Cards"
assert_focus_contains "nasha_org.initial_card" "7:48|Чего достигла наша организация|Отчёт|Поиск"

# Go up step-by-step to TopBar and traverse every TopBar item
press_key 19 0.3; assert_focus_contains "nasha_org.rail1_header" "Все|Случайно|Смотреть все"
press_key 19 0.3; assert_focus_contains "nasha_org.cat_header" "Воспроизвести все|В случайном порядке"
press_key 19 0.3; assert_focus_contains "nasha_org.topbar" "Главная|Новые видео|Категории"

for _ in 1 2 3 4 5; do press_key 21 0.2; done
assert_focus_contains "nasha_org.topbar_back" "←"
press_key 22 0.2; assert_focus_contains "nasha_org.topbar_home" "Главная"
press_key 22 0.2; assert_focus_contains "nasha_org.topbar_latest" "Новые видео"
press_key 22 0.2; assert_focus_contains "nasha_org.topbar_categories" "Категории"
press_key 22 0.2; assert_focus_contains "nasha_org.topbar_quality" "HD"
press_key 22 0.2; assert_focus_contains "nasha_org.topbar_language" "Русский|English|Українська"

# Go back to Главная and step Down step-by-step into category header & Rail 1 cards
for _ in 1 2 3 4; do press_key 21 0.2; done
assert_focus_contains "nasha_org.topbar_home_again" "Главная"
press_key 20 0.3; assert_focus_contains "nasha_org.hdr_playAll" "Воспроизвести все"
press_key 22 0.25; assert_focus_contains "nasha_org.hdr_shuffle" "В случайном порядке"
press_key 20 0.3; assert_focus_contains "nasha_org.rail1_hdr" "Все|Случайно|Смотреть все"
press_key 20 0.35; assert_focus_contains "nasha_org.rail1_card_entry" "7:48|Чего достигла наша организация|Поиск|Отчёт"

# REGRESSION CHECK: Down -> Up and Down -> Down -> Up -> Up must NOT drift rightward!
press_key 20 0.35; assert_focus_contains "nasha_org.drift_check_r2_hdr_1" "Все|Случайно"
press_key 19 0.35; assert_focus_contains "nasha_org.drift_check_back_to_card0_1" "7:48|Чего достигла наша организация"
press_key 20 0.35
press_key 20 0.35; assert_focus_contains "nasha_org.drift_check_r2_card0" "7:08|Музей в бельгийском филиале"
press_key 19 0.35; assert_focus_contains "nasha_org.drift_check_back_to_r2_hdr" "Все|Случайно"
press_key 19 0.35; assert_focus_contains "nasha_org.drift_check_back_to_card0_2" "7:48|Чего достигла наша организация"

# CRITICAL USER SCENARIO: Scroll Rail 1 past card 0 (RIGHT x 4), go UP to buttons,
# then press DOWN from ALL three buttons (Все, Случайно, Смотреть все ->) and verify it enters a video card!
for _ in 1 2 3 4; do press_key 22 0.3; done
assert_focus_contains "nasha_org.rail1_scrolled_card4" "[0-9]+:[0-9]{2}"

press_key 19 0.3; assert_focus_contains "nasha_org.back_to_rail1_playAll_after_scroll" "Все"
press_key 20 0.35; assert_focus_contains "nasha_org.down_from_playAll_enters_card" "[0-9]+:[0-9]{2}"

press_key 19 0.3; press_key 22 0.25
assert_focus_contains "nasha_org.on_rail1_shuffle_after_scroll" "Случайно"
press_key 20 0.35; assert_focus_contains "nasha_org.down_from_shuffle_enters_card" "[0-9]+:[0-9]{2}"

press_key 19 0.3; press_key 22 0.25; press_key 22 0.25
assert_focus_contains "nasha_org.on_rail1_seeAll_after_scroll" "Смотреть все"
press_key 20 0.35; assert_focus_contains "nasha_org.down_from_seeAll_enters_card" "[0-9]+:[0-9]{2}"

# Step Down into Rail 2 (Вефиль) header -> Down into Rail 2 card
press_key 20 0.35; assert_focus_contains "nasha_org.rail2_header" "Все|Случайно|Смотреть все"
press_key 20 0.35; assert_focus_contains "nasha_org.rail2_card" "[0-9]+:[0-9]{2}"

echo "▶ 3. Player Screen D-Pad traversal across center gap, Timeline, Back & Hidden HUD"
press_key 66 2.0
assert_focus_contains "player.play_pause" "⏸|▶"
press_key 22 0.25; assert_focus_contains "player.fwd15" "\+15с"
press_key 22 0.25; assert_focus_contains "player.next" "След"
press_key 22 0.25; assert_focus_contains "player.mute_across_gap" "Звук|Без зв"
press_key 22 0.25; assert_focus_contains "player.cc_or_speed" "CC|Скорость"
press_key 22 0.25; assert_focus_contains "player.speed_or_hd" "Скорость|HD"
press_key 19 0.25; assert_focus_contains "player.timeline" "^\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\|$"
press_key 19 0.25; assert_focus_contains "player.back" "Назад"
press_key 20 0.25; assert_focus_contains "player.back_to_timeline" "^\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\|$"
press_key 20 0.25; assert_focus_contains "player.back_to_playpause" "⏸|▶"

# Hide HUD with Back, wake HUD with Down
press_key 4 0.3
press_key 20 0.4
assert_focus_contains "player.wake_hud" "⏸|▶"

echo "─────────────────────────────────────────────────────────"
echo "E2E Summary: $PASS_COUNT passed, $FAIL_COUNT failed"
[ "$FAIL_COUNT" -eq 0 ]
