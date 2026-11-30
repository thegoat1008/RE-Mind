#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
case "${1:-}" in ''|--import-policy) ;; *) echo "사용법: bash scripts/start-oni.sh [--import-policy]" >&2; exit 2;; esac
if [[ -z ${JAVA_HOME:-} && -x /usr/libexec/java_home ]]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 17)
  export JAVA_HOME
fi
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}java
command -v "$java_bin" >/dev/null || { echo 'JDK 17을 설치하고 JAVA_HOME을 지정해 주세요.' >&2; exit 1; }
if ! command -v node >/dev/null; then
  bundled="$HOME/.cache/codex-runtimes/codex-primary-runtime/dependencies"
  if [[ -x "$bundled/node/bin/node" ]]; then export PATH="$bundled/node/bin:$bundled/bin/fallback:$PATH"; fi
fi
command -v node >/dev/null || { echo 'Node.js 22.12 이상이 필요해요.' >&2; exit 1; }
rag_options=()
if [[ -n ${RAG_ENV_FILE:-} ]]; then
  [[ -r $RAG_ENV_FILE ]] || { echo 'RAG_ENV_FILE 경로를 확인해 주세요.' >&2; exit 1; }
  [[ $RAG_ENV_FILE = /* ]] || RAG_ENV_FILE="$PWD/$RAG_ENV_FILE"
  rag_options+=("--spring.config.additional-location=file:${RAG_ENV_FILE}[.properties]")
fi
for port in 8081 8083 5180; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "포트 $port 사용 중. 먼저 해당 서버를 종료해 주세요." >&2; exit 1
  fi
done
cd "$root/frontend"
if [[ ! -f node_modules/vite/bin/vite.js ]]; then
  if command -v npm >/dev/null; then npm ci
  elif command -v pnpm >/dev/null; then pnpm install --frozen-lockfile --store-dir ../.pnpm-store
  else echo '프론트 설치에 npm 또는 pnpm이 필요해요.' >&2; exit 1; fi
fi
cd "$root/backend"
./gradlew --console=plain bootJar
jar=build/libs/remind-backend-0.0.1-SNAPSHOT.jar
if [[ ${1:-} = --import-policy || ! -s data/rag.mv.db ]]; then
  echo '공공 API에서 치매 관련 정책을 가져옵니다.'
  if ! "$java_bin" -jar "$jar" ${rag_options[@]+"${rag_options[@]}"} \
      --spring.profiles.active=rag,rag-local,rag-import --spring.main.web-application-type=none \
      --rag.import.source=welfare --rag.import.query=치매; then
    echo '정책 수집 실패. 저장된 자료로 시작합니다. 종료 후 --import-policy로 다시 수집할 수 있어요.' >&2
  fi
fi

pids=()
cleanup() {
  if (( ${#pids[@]} )); then
    kill "${pids[@]}" 2>/dev/null || true
    wait "${pids[@]}" 2>/dev/null || true
  fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

"$java_bin" -jar "$jar" --spring.profiles.active=community-local &
community_pid=$!; pids+=("$community_pid")
"$java_bin" -jar "$jar" ${rag_options[@]+"${rag_options[@]}"} --spring.profiles.active=rag,rag-local \
  --rag.allowed-origins=http://localhost:5180,http://127.0.0.1:5180 &
rag_pid=$!; pids+=("$rag_pid")

wait_for_api() {
  local pid=$1 url=$2
  for ((attempt=0; attempt<90; attempt++)); do
    kill -0 "$pid" 2>/dev/null || { echo "서버 종료: $url (위 로그를 확인하세요.)" >&2; return 1; }
    if curl -fsS --max-time 2 "$url" >/dev/null 2>&1; then return 0; fi
    sleep 1
  done
  echo "서버 준비 시간 초과: $url" >&2; return 1
}
wait_for_api "$community_pid" http://127.0.0.1:8081/api/health
wait_for_api "$rag_pid" http://127.0.0.1:8083/api/chatbot/config
cd "$root/frontend"
node node_modules/vite/bin/vite.js --mode community --host 127.0.0.1 --port 5180 --strictPort &
frontend_pid=$!; pids+=("$frontend_pid")
wait_for_api "$frontend_pid" http://127.0.0.1:5180/api/chatbot/config
curl -fsS http://127.0.0.1:5180/api/chatbot/config | node -e 'const c=JSON.parse(require("fs").readFileSync(0)); if(c.provider!=="gemini") process.exit(1); console.log(c.configured ? "Gemini 키 설정됨. 첫 답변에서 연결을 확인합니다." : "Gemini 키가 비어 있어요. backend/.env.rag 설정 후 다시 실행하세요.")'
curl -fsS http://127.0.0.1:5180/api/chatbot/knowledge/status | node -e 'const n=JSON.parse(require("fs").readFileSync(0)).documents.POLICY||0; console.log("정책 자료",n,"건"); if (!n) console.log("종료 후 --import-policy 옵션으로 정책을 수집하세요.")'
echo '온이 채팅 http://127.0.0.1:5180/#/chat (종료 Ctrl+C)'
while sleep 2; do
  for pid in "${pids[@]}"; do kill -0 "$pid" 2>/dev/null || { echo '서버가 종료됐어요. 위 로그를 확인하세요.' >&2; exit 1; }; done
done
