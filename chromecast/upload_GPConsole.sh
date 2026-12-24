#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# upload_GPConsole.sh — Шелл-раннер для Gradle-тасок публикации в Google Play
#
# Вся логика версионирования, генерации release notes из CHANGELOG.txt, сборки AAB,
# подписи, публикации в Google Play Console и копирования в dist/ управляется Gradle.
#
# Примеры использования:
#   ./upload_GPConsole.sh                      # Автоинкремент patch и публикация в alpha + internal
#   ./upload_GPConsole.sh --status             # Проверить live-статус треков и релизов в Google Play
#   ./upload_GPConsole.sh --listings           # Загрузить тексты и скриншоты из app/src/main/play/listings/
#   ./upload_GPConsole.sh --bootstrap-play     # Скачать текущее описание и графику из Google Play Console
#   ./upload_GPConsole.sh --bump=minor         # Автоинкремент minor и публикация в alpha + internal
#   ./upload_GPConsole.sh --bump=major         # Автоинкремент major и публикация в alpha + internal
#   ./upload_GPConsole.sh --track=internal     # Публикация ТОЛЬКО в указанный трек (internal / alpha / beta / production)
#   ./upload_GPConsole.sh --promote-to=beta    # Продвинуть текущий релиз из alpha в beta
#   ./upload_GPConsole.sh --version=1.2.0      # Релиз с указанной версией
#   ./upload_GPConsole.sh --no-bump            # Публикация текущей версии без инкремента version.properties (alpha + internal)
#   ./upload_GPConsole.sh --no-tag             # Не создавать git-тег после публикации
#
# Либо напрямую через Gradle:
#   ./gradlew publishReleaseWithBump
#   ./gradlew playStatus
#   ./gradlew publishReleaseWithBump -Ptrack=internal
#   ./gradlew publishReleaseBundle
#   ./gradlew printVersion
#   ./gradlew bumpVersionPatch
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# 1. Настройка окружения (Brew / Java / Android SDK)
for BREW_CANDIDATE in "/opt/homebrew/bin/brew" "/usr/local/bin/brew" "$HOME/.linuxbrew/bin/brew"; do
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
        "/usr/lib/jvm/java-21-openjdk-amd64"; do
        if [ -x "${JAVA_CANDIDATE}/bin/java" ]; then
            export JAVA_HOME="$JAVA_CANDIDATE"
            export PATH="$JAVA_HOME/bin:$PATH"
            break
        fi
    done
fi

if [ -z "${ANDROID_HOME:-}" ]; then
    for SDK_CANDIDATE in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "/opt/android-sdk"; do
        if [ -d "$SDK_CANDIDATE" ]; then
            export ANDROID_HOME="$SDK_CANDIDATE"
            break
        fi
    done
fi

# 2. Разбор аргументов
GRADLE_TASK="publishReleaseWithBump"
GRADLE_ARGS=()
SELECTED_TRACK="alpha"
HAS_EXPLICIT_TRACK=false
PROMOTE_TO_TRACK=""
IS_PLAY_METADATA_ONLY=false
SYNC_INTERNAL_AFTER_ALPHA=false

for arg in "$@"; do
    case "$arg" in
        --status|status)
            GRADLE_TASK="playStatus"
            IS_PLAY_METADATA_ONLY=true
            ;;
        --listings|--publish-listings|listings)
            GRADLE_TASK="publishReleaseListing"
            IS_PLAY_METADATA_ONLY=true
            ;;
        --bootstrap-play|--bootstrap|bootstrap)
            GRADLE_TASK="bootstrapReleaseListing"
            GRADLE_ARGS+=("--no-products" "--no-subscriptions")
            IS_PLAY_METADATA_ONLY=true
            ;;
        --track=*)
            SELECTED_TRACK="${arg#*=}"
            HAS_EXPLICIT_TRACK=true
            GRADLE_ARGS+=("-Ptrack=${SELECTED_TRACK}")
            ;;
        --promote-to=*)
            GRADLE_TASK="promoteReleaseArtifact"
            PROMOTE_TO_TRACK="${arg#*=}"
            GRADLE_ARGS+=("-Ptrack=${SELECTED_TRACK}" "-PpromoteTrack=${PROMOTE_TO_TRACK}" "-PnoTag=true")
            ;;
        --bump=*)
            GRADLE_ARGS+=("-Pbump=${arg#*=}")
            ;;
        --version=*)
            GRADLE_ARGS+=("-PversionName=${arg#*=}")
            ;;
        --no-bump)
            GRADLE_TASK="publishReleaseBundle"
            ;;
        --no-tag)
            GRADLE_ARGS+=("-PnoTag=true")
            ;;
        -h|--help)
            echo "Usage: ./upload_GPConsole.sh [versionName] [--status] [--listings] [--bootstrap-play] [--track=TRACK] [--promote-to=TRACK] [--bump=patch|minor|major] [--no-bump] [--no-tag]"
            echo "Default: auto-bump patch in version.properties, generate release notes, sign AAB, publish to Google Play tracks 'alpha' + 'internal'."
            exit 0
            ;;
        *)
            if [[ "$arg" =~ ^[0-9]+(\.[0-9]+)*$ ]]; then
                GRADLE_ARGS+=("-PversionName=$arg")
            else
                GRADLE_ARGS+=("$arg")
            fi
            ;;
    esac
done

if [ "$IS_PLAY_METADATA_ONLY" = false ] && [ "$HAS_EXPLICIT_TRACK" = false ] && [ -z "$PROMOTE_TO_TRACK" ]; then
    GRADLE_ARGS+=("-Ptrack=${SELECTED_TRACK}")
    SYNC_INTERNAL_AFTER_ALPHA=true
fi

# 3. Загрузка секретов из macOS Keychain во временную директорию с автоочисткой
SECRETS_SCRIPT="${SCRIPT_DIR}/../scripts/secrets.sh"
SECRETS_TMPDIR=""
cleanup_secrets() {
    if [ -n "${SECRETS_TMPDIR}" ] && [ -d "${SECRETS_TMPDIR}" ]; then
        rm -rf "${SECRETS_TMPDIR}"
    fi
}
trap cleanup_secrets EXIT

if [ -x "$SECRETS_SCRIPT" ]; then
    SECRETS_TMPDIR="$(mktemp -d)"
    chmod 700 "$SECRETS_TMPDIR"

    if [ -z "${GOOGLE_PLAY_JSON_PATH:-}" ]; then
        if "$SECRETS_SCRIPT" get-file "GOOGLE_PLAY_SERVICE_ACCOUNT_B64" "${SECRETS_TMPDIR}/play-service-account.json" 2>/dev/null; then
            export GOOGLE_PLAY_JSON_PATH="${SECRETS_TMPDIR}/play-service-account.json"
        fi
    fi

    if [ "$IS_PLAY_METADATA_ONLY" = false ] && [ -z "${ANDROID_KEYSTORE_PATH:-}" ] && [ ! -f "${SCRIPT_DIR}/keystore/upload-keystore.jks" ]; then
        if "$SECRETS_SCRIPT" get-file "ANDROID_UPLOAD_KEYSTORE_B64" "${SECRETS_TMPDIR}/upload-keystore.jks" 2>/dev/null; then
            export ANDROID_KEYSTORE_PATH="${SECRETS_TMPDIR}/upload-keystore.jks"
            export ANDROID_KEYSTORE_PASSWORD="$("$SECRETS_SCRIPT" get ANDROID_KEYSTORE_PASSWORD 2>/dev/null || true)"
            export ANDROID_KEY_ALIAS="$("$SECRETS_SCRIPT" get ANDROID_KEY_ALIAS 2>/dev/null || true)"
            export ANDROID_KEY_PASSWORD="$("$SECRETS_SCRIPT" get ANDROID_KEY_PASSWORD 2>/dev/null || true)"
        fi
    fi
fi

# 4. Запуск Gradle-таски
echo "━━━ Запуск Gradle ($GRADLE_TASK) ━━━"
if [ ${#GRADLE_ARGS[@]} -gt 0 ]; then
    ./gradlew "$GRADLE_TASK" "${GRADLE_ARGS[@]}"
else
    ./gradlew "$GRADLE_TASK"
fi

if [ "$SYNC_INTERNAL_AFTER_ALPHA" = true ]; then
    echo "━━━ Дублирование релиза в трек internal (мгновенный доступ без проверки) ━━━"
    ./gradlew promoteReleaseArtifact -Ptrack=alpha -PpromoteTrack=internal -PnoTag=true
fi
