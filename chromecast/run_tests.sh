#!/usr/bin/env bash
set -euo pipefail

# ─────────────────────────────────────────────────
# run_tests.sh — Run Android Unit, Release & UI tests with HTML report
# Usage: ./run_tests.sh [--unit | --ui | --all] [--open]
# ─────────────────────────────────────────────────

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
MODE="unit"
AUTO_OPEN=false

GREEN='\033[0;32m'
CYAN='\033[0;36m'
NC='\033[0m'

while [[ $# -gt 0 ]]; do
    case "$1" in
        --unit|-u)
            MODE="unit"
            shift
            ;;
        --ui)
            MODE="ui"
            shift
            ;;
        --all|-a)
            MODE="all"
            shift
            ;;
        --open|-o)
            AUTO_OPEN=true
            shift
            ;;
        *)
            shift
            ;;
    esac
done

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

cd "$PROJECT_DIR"

if [ "$MODE" = "unit" ] || [ "$MODE" = "all" ]; then
    echo -e "${CYAN}━━━ Running Unit Tests (testDebugUnitTest) ━━━${NC}"
    ./gradlew testDebugUnitTest
    echo -e "${CYAN}━━━ Running Store Packaging & Runner Tests (test:release) ━━━${NC}"
    npm run test:release
    REPORT_PATH="${PROJECT_DIR}/app/build/reports/tests/testDebugUnitTest/index.html"
    echo -e "${GREEN}✓ Unit test report:${NC} ${REPORT_PATH}"
    if [ "$AUTO_OPEN" = true ] && [ -f "$REPORT_PATH" ]; then
        open "$REPORT_PATH" 2>/dev/null || xdg-open "$REPORT_PATH" 2>/dev/null || true
    fi
fi

if [ "$MODE" = "ui" ] || [ "$MODE" = "all" ]; then
    echo -e "${CYAN}━━━ Running Instrumented UI Tests (connectedDebugAndroidTest) ━━━${NC}"
    ./gradlew connectedDebugAndroidTest
    UI_REPORT_PATH="${PROJECT_DIR}/app/build/reports/androidTests/connected/debug/index.html"
    echo -e "${GREEN}✓ UI test report:${NC} ${UI_REPORT_PATH}"
    if [ "$AUTO_OPEN" = true ] && [ -f "$UI_REPORT_PATH" ]; then
        open "$UI_REPORT_PATH" 2>/dev/null || xdg-open "$UI_REPORT_PATH" 2>/dev/null || true
    fi
fi
