package com.remind.familyai;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import tools.jackson.databind.json.JsonMapper;

import static com.remind.familyai.Models.*;
import static org.junit.jupiter.api.Assertions.*;

class FamilyServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-24T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    private KnowledgeBase knowledge;
    private FamilyService service;
    private MockHttpSession session;
    @BeforeEach void setup() {
        knowledge = new KnowledgeBase(JsonMapper.builder().build());
        service = new FamilyService(new DemoPlanner(), knowledge, CLOCK);
        session = new MockHttpSession();
    }
    @Test void chatDoesNotWriteAndAuthorIsDifferentFromCaregiver() {
        var response = service.chat(session, request("2026-10-25 15:00 병원 일정 등록 엄마"));
        assertEquals(0, service.view(session).entries().size());
        var saved = confirm(response);
        assertEquals("demo-me", saved.state().entries().get(0).authorId());
        assertEquals("demo-mom", saved.state().entries().get(0).caregiverId());
        var assignment = service.chat(session, request("2026-10-25 주 보호자 아빠"));
        confirm(assignment);
        var state = service.view(session);
        assertEquals("demo-dad", state.dayCaregivers().get(0).caregiverId());
        assertEquals("demo-me", state.dayCaregivers().get(0).assignedBy());
        assertEquals("demo-mom", state.entries().get(0).caregiverId());
    }
    @Test void requestRetryReturnsSameProposalButChangedBodyConflicts() {
        var request = request("2026-10-24 기록: 산책 후 편안해 보였어요");
        var first = service.chat(session, request);
        assertEquals(first, service.chat(session, request));
        var changed = new ChatRequest(request.requestId(), "다른 내용", request.selectedDate(), "TEXT");
        assertProblem(409, "REQUEST_ID_REUSED", () -> service.chat(session, changed));
        confirm(first);
        assertTrue(confirm(first).alreadyConfirmed());
        assertEquals(1, service.view(session).entries().size());
    }
    @Test void sessionsCannotReadOrConfirmEachOthersProposal() {
        var response = service.chat(session, request("2026-10-24 기록: 잘 주무셨어요"));
        MockHttpSession stranger = new MockHttpSession();
        assertNotEquals(service.view(session).familyId(), service.view(stranger).familyId());
        assertProblem(404, "PROPOSAL_NOT_FOUND", () -> service.confirm(stranger, response.proposals().get(0).id(), new ConfirmRequest(0)));
        confirm(response);
        assertTrue(service.view(stranger).entries().isEmpty());
    }
    @Test void stateChangeRejectsOldProposalWithoutAnyWrite() {
        var first = service.chat(session, request("2026-10-24 기록: 첫 기록"));
        var old = service.chat(session, request("2026-10-24 기록: 오래된 제안"));
        confirm(first);
        assertProblem(409, "STALE_BOARD", () -> confirm(old));
        assertEquals(1, service.view(session).entries().size());
    }
    @Test void missingTimeAndInvalidCalendarDateCannotSave() {
        var response = service.chat(session, request("2026-10-25 병원 일정 등록"));
        assertEquals(List.of("time"), response.proposals().get(0).missingFields());
        assertProblem(422, "INCOMPLETE_PROPOSAL", () -> confirm(response));
        assertProblem(400, "INVALID_DATE", () -> service.chat(session, new ChatRequest(UUID.randomUUID().toString(), "기록", "2026-02-30", "TEXT")));
        assertTrue(service.view(session).entries().isEmpty());
    }
    @Test void selectedDayFallbackIsOnlyForExplicitCareNote() {
        var implicit = service.chat(session, request("기록: 물을 마셨어요"));
        assertTrue(implicit.proposals().get(0).missingFields().contains("date"));
        var explicit = service.chat(session, request("선택한 날 기록: 물을 마셨어요"));
        assertEquals("2026-10-24", explicit.proposals().get(0).action().date());
    }
    @Test void modelCannotInventDateOrTimeFromSelectedCalendarDay() {
        var action = new ActionDraft("EVENT", "2026-10-24", "15:00", "병원 방문", "", "", List.of());
        FamilyService fake = fake(new ModelPlan("확인해 주세요", List.of(), List.of(action)));
        var response = fake.chat(session, request("병원 일정 등록해줘"));
        assertEquals(List.of("date", "time"), response.proposals().get(0).missingFields());
        assertProblem(422, "INCOMPLETE_PROPOSAL", () -> fake.confirm(session, response.proposals().get(0).id(), new ConfirmRequest(0)));
    }
    @Test void modelUnknownSourceCaregiverOrEvidenceIsRejected() {
        assertBadPlan(new ModelPlan("안내", List.of("invented"), List.of()));
        assertBadPlan(new ModelPlan("안내 https://invented.example/", List.of(), List.of()));
        assertBadPlan(new ModelPlan("확인", List.of(), List.of(new ActionDraft("DAY_CAREGIVER", "2026-10-24", "", "", "", "unknown-member", List.of()))));
        assertBadPlan(new ModelPlan("확인", List.of(), List.of(new ActionDraft("MANUAL_ITEM", "", "", "", "관찰", "", List.of("other-family-note")))));
        assertTrue(service.view(session).entries().isEmpty());
    }
    @Test void manualRequiresSavedObservationAndLinksItsEvidence() {
        assertTrue(service.chat(session, request("설명서 후보 만들어줘")).proposals().isEmpty());
        confirm(service.chat(session, request("2026-10-24 기록: 산책 후 편안해 보였어요")));
        var response = service.chat(session, request("설명서 후보 만들어줘"));
        assertTrue(service.view(session).manualItems().isEmpty());
        String source = service.view(session).entries().get(0).id();
        assertEquals(List.of(source), response.proposals().get(0).action().evidenceIds());
        confirm(response);
        assertEquals(List.of(source), service.view(session).manualItems().get(0).sourceEntryIds());
        assertEquals("demo-me", service.view(session).manualItems().get(0).confirmedBy());
    }
    @Test void batchAppliesAllActionsAtomicallyAndRetryDoesNotDuplicate() {
        var response = service.chat(session, request("2026-10-25 15:00 병원 일정 등록\n2026-10-25 기록: 점심을 드셨어요"));
        assertEquals(2, response.proposals().size());
        var saved = service.confirmBatch(session, response.requestId(), new ConfirmRequest(0));
        assertFalse(saved.alreadyConfirmed());
        assertEquals(2, saved.state().entries().size());
        assertEquals(1, saved.state().boardVersion());
        assertTrue(service.confirmBatch(session, response.requestId(), new ConfirmRequest(0)).alreadyConfirmed());
        assertEquals(2, service.view(session).entries().size());
    }
    @Test void incompleteBatchWritesNothingAndPartialSingleSaveCannotBeRepeatedByBatch() {
        var incomplete = service.chat(session, request("2026-10-25 병원 일정 등록\n2026-10-25 기록: 점심을 드셨어요"));
        assertProblem(422, "INCOMPLETE_PROPOSAL", () -> service.confirmBatch(session, incomplete.requestId(), new ConfirmRequest(0)));
        assertTrue(service.view(session).entries().isEmpty());
        var complete = service.chat(session, request("2026-10-25 15:00 병원 일정 등록\n2026-10-25 기록: 점심을 드셨어요"));
        service.confirm(session, complete.proposals().get(0).id(), new ConfirmRequest(0));
        assertProblem(409, "PARTIAL_BATCH", () -> service.confirmBatch(session, complete.requestId(), new ConfirmRequest(0)));
        assertEquals(1, service.view(session).entries().size());
    }
    @Test void invalidModelDateAndUngroundedCaregiverAreRejected() {
        assertBadPlan(new ModelPlan("확인", List.of(), List.of(new ActionDraft("EVENT", "2026-02-30", "15:00", "방문", "", "", List.of()))));
        assertBadPlan(new ModelPlan("확인", List.of(), List.of(new ActionDraft("DAY_CAREGIVER", "2026-10-24", "", "", "", "demo-mom", List.of()))));
    }
    @Test void oldPendingProposalsExpireWhenCacheBoundReached() {
        var old = service.chat(session, request("2026-10-24 기록: 첫 제안"));
        for (int i = 0; i < 128; i++) service.chat(session, request("2026-10-24 기록: 제안 " + i));
        assertProblem(404, "PROPOSAL_NOT_FOUND", () -> confirm(old));
    }
    @Test void ordinaryEmpathyCannotAuthorizeModelWriteProposal() {
        var plan = new ModelPlan("확인", List.of(), List.of(new ActionDraft("CARE_NOTE", "2026-10-24", "", "기록", "힘들었음", "", List.of())));
        var fake = fake(plan);
        assertProblem(502, "INVALID_MODEL_RESPONSE", () -> fake.chat(session, request("오늘 너무 힘들어. 이야기 좀 들어줘")));
        assertTrue(fake.view(session).entries().isEmpty());
    }
    @Test void demoNegationAndMultipleActionsOnSameLineAskForClarification() {
        assertTrue(service.chat(session, request("2026-10-25 15:00 병원 말고 산책 일정 등록")).proposals().isEmpty());
        assertTrue(service.chat(session, request("2026-10-25 기록: 식사함 그리고 병원 일정 등록")).proposals().isEmpty());
        assertTrue(service.view(session).entries().isEmpty());
    }
    private void assertBadPlan(ModelPlan plan) {
        FamilyService fake = fake(plan);
        assertProblem(502, "INVALID_MODEL_RESPONSE", () -> fake.chat(new MockHttpSession(), request("내용 확인")));
    }
    private FamilyService fake(ModelPlan plan) {
        return new FamilyService(new Planner() {
            public ModelPlan plan(Context context) { return plan; }
            public String provider() { return "fake"; }
            public boolean configured() { return true; }
        }, knowledge, CLOCK);
    }
    private ConfirmResponse confirm(ChatResponse response) {
        Proposal p = response.proposals().get(0);
        return service.confirm(session, p.id(), new ConfirmRequest(p.boardVersion()));
    }
    private static ChatRequest request(String message) { return new ChatRequest(UUID.randomUUID().toString(), message, "2026-10-24", "TEXT"); }
    private static void assertProblem(int status, String code, org.junit.jupiter.api.function.Executable call) {
        Problem e = assertThrows(Problem.class, call);
        assertEquals(status, e.status());
        assertEquals(code, e.code());
    }
}
