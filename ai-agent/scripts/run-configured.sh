#!/usr/bin/env bash
set -euo pipefail
RAG_SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# application.properties imports this project's .env; no key is placed in source.
exec /bin/bash "$RAG_SCRIPT_DIR/gradle.sh" bootRun
