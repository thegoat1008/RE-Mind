#!/usr/bin/env bash
set -euo pipefail

RAG_PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$RAG_PROJECT_DIR"

if [[ "$(uname -s)" == "Darwin" ]]; then
  if ! RAG_JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null)"; then
    echo "JDK 17을 찾지 못했습니다. 설치 후 다시 실행해 주세요." >&2
    exit 1
  fi
  export JAVA_HOME="$RAG_JAVA_HOME"
fi

# Keep build caches local and ignored by Git, without changing global settings.
export GRADLE_USER_HOME="${RAG_GRADLE_CACHE:-$RAG_PROJECT_DIR/.gradle-user-home}"
exec /bin/bash ./gradlew "$@" --console=plain --no-watch-fs
