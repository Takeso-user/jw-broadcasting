#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# tag_release.sh — Создаёт и пушит аннотированные git-теги для релизов в сторы.
#
# Формат тегов:
#   Chromecast (Google TV): chromecast-<versionName>   (например: chromecast-1.0.1)
#   Tizen (Samsung TV):     tizen-<version>            (например: tizen-1.0.0)
#
# Использование:
#   ./scripts/tag_release.sh --platform chromecast [--version 1.0.1] [--build 2]
#   ./scripts/tag_release.sh --platform tizen [--version 1.0.0]
#   ./scripts/tag_release.sh --platform both
#
# Опции:
#   --platform <chromecast|tizen|both>  Платформа (по умолчанию: chromecast)
#   --version <ver>                     Версия приложения (если не указана — читается из version.properties / config.xml)
#   --build <num>                       Номер сборки / versionCode (если не указан — читается автоматически)
#   --commit <ref>                      Коммит для тега (по умолчанию: HEAD)
#   --remote <name>                     Имя git remote (по умолчанию: origin)
#   --no-push                           Создать тег(и) только локально без git push
#   --force                             Переместить существующий тег, если он указывает на другой коммит
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

PLATFORM="chromecast"
VERSION=""
BUILD=""
COMMIT_REF="HEAD"
REMOTE="origin"
SHOULD_PUSH=true
FORCE_TAG=false

GREEN='\033[0;32m'
CYAN='\033[0;36m'
YELLOW='\033[0;33m'
RED='\033[0;31m'
NC='\033[0m'

while [[ $# -gt 0 ]]; do
    case "$1" in
        --platform)
            PLATFORM="${2:-}"
            shift 2
            ;;
        --platform=*)
            PLATFORM="${1#*=}"
            shift
            ;;
        --version)
            VERSION="${2:-}"
            shift 2
            ;;
        --version=*)
            VERSION="${1#*=}"
            shift
            ;;
        --build)
            BUILD="${2:-}"
            shift 2
            ;;
        --build=*)
            BUILD="${1#*=}"
            shift
            ;;
        --commit)
            COMMIT_REF="${2:-HEAD}"
            shift 2
            ;;
        --commit=*)
            COMMIT_REF="${1#*=}"
            shift
            ;;
        --remote)
            REMOTE="${2:-origin}"
            shift 2
            ;;
        --remote=*)
            REMOTE="${1#*=}"
            shift
            ;;
        --no-push)
            SHOULD_PUSH=false
            shift
            ;;
        --force)
            FORCE_TAG=true
            shift
            ;;
        -h|--help)
            sed -n '2,23p' "$0" | sed 's/^# \{0,1\}//'
            exit 0
            ;;
        *)
            echo -e "${RED}✗ Неизвестный аргумент: $1${NC}" >&2
            exit 1
            ;;
    esac
done

if [[ "$PLATFORM" != "chromecast" && "$PLATFORM" != "tizen" && "$PLATFORM" != "both" ]]; then
    echo -e "${RED}✗ Укажите --platform chromecast, --platform tizen или --platform both${NC}" >&2
    exit 1
fi

if ! git -C "$REPO_ROOT" rev-parse --git-dir >/dev/null 2>&1; then
    echo -e "${YELLOW}⚠️ Текущая директория не является git-репозиторием, тегирование пропущено.${NC}"
    exit 0
fi

TARGET_SHA="$(git -C "$REPO_ROOT" rev-parse "${COMMIT_REF}^{commit}")"
TARGET_SHORT="$(git -C "$REPO_ROOT" rev-parse --short "$TARGET_SHA")"

read_chromecast_version() {
    local props="${REPO_ROOT}/chromecast/version.properties"
    local major="1" minor="0" patch="0" code="1"
    if [ -f "$props" ]; then
        major=$(grep -E '^VERSION_MAJOR=' "$props" | tail -n1 | cut -d'=' -f2 | tr -d '\r[:space:]' || echo "1")
        minor=$(grep -E '^VERSION_MINOR=' "$props" | tail -n1 | cut -d'=' -f2 | tr -d '\r[:space:]' || echo "0")
        patch=$(grep -E '^VERSION_PATCH=' "$props" | tail -n1 | cut -d'=' -f2 | tr -d '\r[:space:]' || echo "0")
        code=$(grep -E '^VERSION_CODE=' "$props" | tail -n1 | cut -d'=' -f2 | tr -d '\r[:space:]' || echo "1")
    fi
    echo "${major}.${minor}.${patch}|${code}"
}

read_tizen_version() {
    local cfg="${REPO_ROOT}/tizen/config.xml"
    local ver=""
    if [ -f "$cfg" ]; then
        ver=$(python3 -c "import re, pathlib; m = re.search(r'<widget[^>]*version=\"([^\"]+)\"', pathlib.Path('$cfg').read_text()); print(m.group(1) if m else '')" 2>/dev/null || true)
    fi
    echo "${ver}"
}

create_and_push_tag() {
    local tag_name="$1"
    local tag_message="$2"

    if git -C "$REPO_ROOT" rev-parse -q --verify "refs/tags/${tag_name}" >/dev/null 2>&1; then
        local existing_sha
        existing_sha="$(git -C "$REPO_ROOT" rev-parse "${tag_name}^{commit}")"
        if [ "$existing_sha" = "$TARGET_SHA" ]; then
            echo -e "${GREEN}✓ Git-тег ${tag_name} уже установлен на коммите ${TARGET_SHORT}.${NC}"
        elif [ "$FORCE_TAG" = true ]; then
            git -C "$REPO_ROOT" tag -fa "$tag_name" -m "$tag_message" "$TARGET_SHA"
            echo -e "${GREEN}✓ Git-тег ${tag_name} обновлён на коммит ${TARGET_SHORT} (${tag_message}).${NC}"
        else
            local existing_short
            existing_short="$(git -C "$REPO_ROOT" rev-parse --short "$existing_sha")"
            echo -e "${YELLOW}⚠️ Git-тег ${tag_name} уже существует на другом коммите (${existing_short} != ${TARGET_SHORT}). Используйте --force для переноса.${NC}"
            return 0
        fi
    else
        git -C "$REPO_ROOT" tag -a "$tag_name" -m "$tag_message" "$TARGET_SHA"
        echo -e "${GREEN}✓ Создан git-тег ${tag_name} на коммите ${TARGET_SHORT} (${tag_message}).${NC}"
    fi

    if [ "$SHOULD_PUSH" = true ]; then
        if git -C "$REPO_ROOT" remote get-url "$REMOTE" >/dev/null 2>&1; then
            local push_args=("push")
            if [ "$FORCE_TAG" = true ]; then
                push_args+=("--force")
            fi
            push_args+=("$REMOTE" "refs/tags/${tag_name}")
            if git -C "$REPO_ROOT" "${push_args[@]}" >/dev/null 2>&1; then
                echo -e "${GREEN}✓ Тег ${tag_name} отправлен в ${REMOTE}.${NC}"
            else
                echo -e "${YELLOW}⚠️ Не удалось отправить тег ${tag_name} в ${REMOTE}. Выполните вручную: git push ${REMOTE} ${tag_name}${NC}"
            fi
        else
            echo -e "${YELLOW}⚠️ Remote '${REMOTE}' не найден, тег ${tag_name} сохранён локально.${NC}"
        fi
    fi
}

echo -e "${CYAN}▶ Git-тегирование релиза (${PLATFORM}) на коммите ${TARGET_SHORT}...${NC}"

if [ "$PLATFORM" = "chromecast" ] || [ "$PLATFORM" = "both" ]; then
    and_ver=""
    and_code=""
    if [ "$PLATFORM" = "chromecast" ]; then
        and_ver="$VERSION"
        and_code="$BUILD"
    fi
    if [ -z "$and_ver" ] || [ -z "$and_code" ]; then
        IFS='|' read -r detected_ver detected_code <<< "$(read_chromecast_version)"
        [ -z "$and_ver" ] && and_ver="$detected_ver"
        [ -z "$and_code" ] && and_code="$detected_code"
    fi
    if [ -z "$and_ver" ] || [ -z "$and_code" ]; then
        echo -e "${RED}✗ Не удалось определить версию/код Chromecast Android TV.${NC}" >&2
        exit 1
    fi
    create_and_push_tag "chromecast-${and_ver}" "Chromecast Google Play ${and_ver} (${and_code})"
fi

if [ "$PLATFORM" = "tizen" ] || [ "$PLATFORM" = "both" ]; then
    tiz_ver=""
    if [ "$PLATFORM" = "tizen" ]; then
        tiz_ver="$VERSION"
    fi
    if [ -z "$tiz_ver" ]; then
        tiz_ver="$(read_tizen_version)"
    fi
    if [ -z "$tiz_ver" ]; then
        echo -e "${RED}✗ Не удалось определить версию Tizen.${NC}" >&2
        exit 1
    fi
    create_and_push_tag "tizen-${tiz_ver}" "Samsung Tizen Smart TV ${tiz_ver}"
fi

ATTACHED_TAGS="$(git -C "$REPO_ROOT" tag --points-at "$TARGET_SHA" | tr '\n' ' ' | sed 's/ $//')"
if [ -n "$ATTACHED_TAGS" ]; then
    echo -e "${CYAN}  🏷️  Теги на коммите ${TARGET_SHORT}: ${ATTACHED_TAGS}${NC}"
fi
