package com.remind.familyai;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static com.remind.familyai.Models.*;
import static org.assertj.core.api.Assertions.*;

/** Retrieval plumbing tests; these do not measure a model's medical or legal accuracy. */
class DemoRagTest {
    private final KnowledgeBase knowledge = new KnowledgeBase(JsonMapper.builder().build());
    private final DemoPlanner demo = new DemoPlanner();

    @Test void policyAnswerQuotesRetrievedSummaryChunksWithoutRewritingThem() {
        String question = "가족이 돌보면 가족요양비를 누구나 받을 수 있나요?";
        List<Knowledge> chunks = knowledge.search(question);
        ModelPlan result = demo.plan(context(question, chunks));

        assertThat(result.evidence()).isNotEmpty().hasSizeLessThanOrEqualTo(2);
        assertThat(result.sourceIds()).containsExactlyElementsOf(result.evidence().stream().map(Evidence::chunkId).toList());
        for (Evidence evidence : result.evidence()) {
            Knowledge chunk = chunks.stream().filter(item -> item.id().equals(evidence.chunkId())).findFirst().orElseThrow();
            assertThat(evidence.quote()).isEqualTo(chunk.text()).hasSizeBetween(20, 600);
        }
        assertThat(result.actions()).isEmpty();
    }

    @Test void policyQuestionAlongsideScheduleKeepsBothEvidenceAndUnsavedAction() {
        String message = "가족요양비 조건을 알려줘\n2026-10-25 15:00 병원 일정 등록";
        ModelPlan result = demo.plan(context(message, knowledge.search(message)));

        assertThat(result.evidence()).isNotEmpty();
        assertThat(result.actions()).singleElement().satisfies(action -> {
            assertThat(action.kind()).isEqualTo("EVENT");
            assertThat(action.date()).isEqualTo("2026-10-25");
            assertThat(action.time()).isEqualTo("15:00");
        });
    }

    @Test void missingKnowledgeDoesNotProduceEvidenceOrPretendCoverage() {
        ModelPlan result = demo.plan(context("상속 분쟁 소송에서 이길 수 있나요?", List.of()));
        assertThat(result.evidence()).isEmpty();
        assertThat(result.sourceIds()).isEmpty();
    }

    @Test void unrelatedChatDoesNotQuoteEvenIfCallerSuppliesAChunk() {
        ModelPlan result = demo.plan(context("오늘 많이 지쳤어요", knowledge.search("가족요양비")));
        assertThat(result.evidence()).isEmpty();
        assertThat(result.sourceIds()).isEmpty();
    }

    @Test void existingNegatedScheduleGuardStillProducesNoWriteAction() {
        String message = "2026-10-25 15:00 병원 말고 산책 일정 등록";
        assertThat(demo.plan(context(message, List.of())).actions()).isEmpty();
    }

    private static Context context(String message, List<Knowledge> docs) {
        return new Context(message, "TEXT", "2026-10-24", "2026-10-24", "Asia/Seoul", "demo-me",
            List.of(new Member("demo-me", "나")), List.of(), List.of(), List.of(), docs);
    }
}
