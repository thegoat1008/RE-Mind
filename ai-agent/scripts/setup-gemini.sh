#!/usr/bin/env bash
set -euo pipefail
RAG_SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
exec python3 "$RAG_SCRIPT_DIR/setup-gemini.py"
