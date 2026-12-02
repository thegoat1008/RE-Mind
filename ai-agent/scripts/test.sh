#!/usr/bin/env bash
set -euo pipefail
RAG_SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
exec /bin/bash "$RAG_SCRIPT_DIR/gradle.sh" test --no-daemon "$@"
