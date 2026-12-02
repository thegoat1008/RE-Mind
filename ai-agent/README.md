# 온이 초기 데모

이 폴더에는 로컬 자료를 검색하는 챗봇과 가족 일정 제안·확정 프로토타입이 들어 있습니다. 현재 팀 앱은 [저장소 실행 안내](../README.md)에 따라 실행할 수 있습니다.

Java 17 / Spring Boot와 HTML·CSS·JavaScript로 만든 챗봇 실행 모듈입니다. Gemini로 실제 대화하고, 정책·법률 질문에는 로컬 자료를 검색해 근거를 검증합니다.

## 실행

VS Code에서 이 `ai-agent` 폴더를 열고 Terminal → Run Task…에서 다음을 선택합니다.

1. **챗봇: API 키 설정** — 터미널에 키를 숨김 입력합니다.
2. **챗봇: 실행** — http://127.0.0.1:8082/ 에서 대화합니다.
3. **챗봇: 테스트** — 자동 테스트를 실행합니다.

자세한 안내는 [실행가이드](실행가이드.md)를 읽으세요. 키가 없으면 대화는 비활성화되며, 실제 응답 성공 여부를 화면에 구분해 표시합니다.

## 구조

- `ChatbotController` → `ChatbotService` → `GeminiChatbotGateway`
- `KnowledgeBase` + `RagEvidenceGate`: 관련 자료 검색과 발췌 검증
- `static/`: 챗봇 전용 화면
- `knowledge/`: 정책·법률 요약 자료와 등록 목록

세션별 대화는 메모리에 임시 저장됩니다. 이 모듈은 로컬 시연용이며 실제 민감한 개인정보를 입력하지 않습니다.

기존 가족 캘린더 데모 소스는 비교를 위해 보관되어 있으나 `family-demo` 프로필에서만 API가 활성화됩니다. 기본 실행은 챗봇 API와 챗봇 화면입니다.

가족 일정 API를 시험하려면 `ai-agent` 폴더에서 아래 명령을 실행합니다. 데모는 가상 일정 데이터를 메모리에 보관합니다.

```bash
AI_PROVIDER=demo bash scripts/gradle.sh bootRun --args='--spring.profiles.active=family-demo'
```

서버가 시작되면 `http://127.0.0.1:8082/api/family-ai/state`에서 초기 상태를 확인할 수 있습니다.
