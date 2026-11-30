#!/usr/bin/env bash
set -euo pipefail
RAG_SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export AI_PROVIDER=gemini
exec /bin/bash "$RAG_SCRIPT_DIR/gradle.sh" bootRun
