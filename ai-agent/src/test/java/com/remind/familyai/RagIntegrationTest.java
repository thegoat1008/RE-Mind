package com.remind.familyai;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import tools.jackson.databind.json.JsonMapper;
import static com.remind.familyai.Models.*;
import static org.assertj.core.api.Assertions.*;

class RagIntegrationTest {
    final KnowledgeBase knowledge = new KnowledgeBase(JsonMapper.builder().build());
    final Clock clock = Clock.fixed(Instant.parse("2026-10-24T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    final MockHttpSession session = new MockHttpSession();
    ChatRequest request(String text) { return new ChatRequest(UUID.randomUUID().toString(), text, "2026-10-24", "TEXT"); }
    FamilyService service(Function<Context, ModelPlan> response) {
        return new FamilyService(new Planner() {
            public ModelPlan plan(Context context) { return response.apply(context); }
            public String provider() { return "test-model"; }
            public boolean configured() { return true; }
        }, knowledge, clock);
    }
    @Test void validExcerptDoesNotPermitModelToAddInventedMoneyOrEligibility() {
        AtomicReference<Knowledge> used = new AtomicReference<>();
        var service = service(context -> {
            var chunk = context.knowledge().get(0); used.set(chunk);
            return new ModelPlan("누구나 매달 100만원을 확정 지급받습니다.", List.of(chunk.id()), List.of(), List.of(new Evidence(chunk.id(), chunk.text())));
        });
        var result = service.chat(session, request("가족요양비는 누구나 받을 수 있나요?"));
        assertThat(result.reply()).doesNotContain("100만원", "확정 지급");
        assertThat(result.rag().status()).isEqualTo("SUPPORTED");
        assertThat(result.sources()).hasSize(1);
        assertThat(result.sources().get(0).text()).isEqualTo(used.get().text());
        assertThat(service.view(session).entries()).isEmpty();
    }
    @Test void validSourceIdWithoutSupportingExcerptAbstains() {
        var service = service(context -> new ModelPlan("무조건 지원됩니다.", List.of(context.knowledge().get(0).id()), List.of()));
        var result = service.chat(session, request("장기요양인정 신청 절차 알려줘"));
        assertThat(result.rag().status()).isEqualTo("UNGROUNDED");
        assertThat(result.reply()).doesNotContain("무조건");
        assertThat(result.sources()).isEmpty();
    }
    @Test void inventedQuoteNeverAppearsAsEvidence() {
        var service = service(context -> {
            String id = context.knowledge().get(0).id();
            return new ModelPlan("지원됩니다", List.of(id), List.of(), List.of(new Evidence(id, "가족이라면 누구든 매달 백만원을 지급받는다는 내용입니다.")));
        });
        var result = service.chat(session, request("가족요양비 알려줘"));
        assertThat(result.rag().status()).isEqualTo("UNGROUNDED");
        assertThat(result.sources()).isEmpty();
    }
    @Test void absentCorpusEvidenceSkipsEvenUnconfiguredModel() {
        AtomicInteger calls = new AtomicInteger();
        var service = new FamilyService(new Planner() {
            public ModelPlan plan(Context context) { calls.incrementAndGet(); throw new AssertionError("No model needed"); }
            public String provider() { return "gemini"; }
            public boolean configured() { return false; }
        }, knowledge, clock);
        var result = service.chat(session, request("상속 소송에서 제가 이길 수 있나요?"));
        assertThat(result.rag().status()).isEqualTo("NO_MATCH");
        assertThat(result.provider()).isEqualTo("retrieval");
        assertThat(calls).hasValue(0);
    }
    @Test void groundedAnswerAndCalendarDraftSurviveTogetherWithoutAutoSave() {
        var service = service(context -> {
            var chunk = context.knowledge().get(0);
            var action = new ActionDraft("EVENT", "2026-10-25", "15:00", "병원 방문", "", "", List.of());
            return new ModelPlan("지원금을 이미 신청했고 병원 예약도 완료했습니다.", List.of(chunk.id()), List.of(action), List.of(new Evidence(chunk.id(), chunk.text())));
        });
        var result = service.chat(session, request("장기요양인정 절차 알려주고 2026-10-25 15:00 병원 일정 등록해줘"));
        assertThat(result.rag().status()).isEqualTo("SUPPORTED");
        assertThat(result.reply()).doesNotContain("예약도 완료", "이미 신청");
        assertThat(result.proposals()).hasSize(1);
        assertThat(service.view(session).entries()).isEmpty();
        var proposal = result.proposals().get(0);
        service.confirm(session, proposal.id(), new ConfirmRequest(proposal.boardVersion()));
        assertThat(service.view(session).entries()).hasSize(1);
    }
}
