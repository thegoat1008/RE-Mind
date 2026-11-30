package com.remind.familyai;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

class KnowledgeBaseTest {
    final JsonMapper json = JsonMapper.builder().build();
    final KnowledgeBase knowledge = new KnowledgeBase(json);
    @TempDir Path directory;

    @Test void unknownLawHasNoPretendCoverage() {
        assertThat(knowledge.search("상속 분쟁의 소송 결과는?")).isEmpty();
        assertThat(knowledge.search("가족 상속 분쟁의 소송 결과는?")).isEmpty();
    }
    @Test void retrievesOfficialFamilyBenefitSourceRatherThanInventedMoney() {
        var found = knowledge.search("가족요양비는 모두 받을 수 있나요?");
        assertThat(found).extracting(Models.Knowledge::id).anyMatch(id -> id.startsWith("law-family-benefit:chunk-"));
        assertThat(found).allSatisfy(doc -> assertThat(doc.sourceUrl()).startsWith("https://"));
    }
    @Test void everydayChatDoesNotForceUnrelatedPolicy() {
        assertThat(knowledge.search("오늘 많이 지쳤어요")).isEmpty();
        assertThat(knowledge.search("차량 보험 비용 알려줘")).isEmpty();
        assertThat(knowledge.search("")).isEmpty();
        assertThat(knowledge.search(null)).isEmpty();
    }
    @Test void understandsBoundedEverydayParaphraseWithoutAnEmbeddingCall() {
        var found = knowledge.search("엄마 돌보는데 나라에서 돈 받을 수 있나요");
        assertThat(found).extracting(Models.Knowledge::id).anyMatch(id -> id.startsWith("law-family-benefit:chunk-"));
        assertThat(found).extracting(Models.Knowledge::id).anyMatch(id -> id.startsWith("nhis-recognition:chunk-"));
        assertThat(knowledge.search("치매 어머니를 낮동안 맡길 곳이 있나요"))
            .extracting(Models.Knowledge::id).anyMatch(id -> id.startsWith("nhis-benefits:chunk-"));
    }
    @Test void everyReturnedExcerptIsAnExactSubstringOfItsRegisteredText() throws Exception {
        Models.Knowledge[] originals;
        try (var input = getClass().getResourceAsStream("/knowledge.json")) {
            originals = json.readValue(input, Models.Knowledge[].class);
        }
        var found = knowledge.search("장기요양 가족요양비 돌봄비용");
        assertThat(found).isNotEmpty().hasSizeLessThanOrEqualTo(4);
        for (var excerpt : found) {
            var original = List.of(originals).stream().filter(d -> excerpt.id().startsWith(d.id() + ":chunk-")).findFirst().orElseThrow();
            assertThat(original.text()).contains(excerpt.text());
            assertThat(excerpt.category()).isEqualTo(original.category());
            assertThat(excerpt.sourceUrl()).isEqualTo(original.sourceUrl());
        }
    }
    @Test void ingestsAllJsonManifestsAndRegisteredUtf8TextFiles() throws Exception {
        Files.createDirectories(directory.resolve("texts"));
        Files.createDirectories(directory.resolve("nested"));
        String original = "낮돌봄 안내입니다. 주야간보호 예약은 기관에서 확인합니다. 한국어 원문을 그대로 보관합니다.";
        Files.writeString(directory.resolve("texts/day.md"), original, StandardCharsets.UTF_8);
        var first = document("day", "기관 이용 안내", null, List.of("주야간보호"));
        first.put("textFile", "texts/day.md");
        write("manifest.json", first);
        write("nested/extra.json", List.of(document("recognition", "인정 조사", "인정조사에는 방문조사 절차가 포함됩니다.", List.of("인정조사"))));
        var indexed = new KnowledgeBase(json, directory);
        assertThat(indexed.search("주야간보호 예약"))
            .anySatisfy(doc -> { assertThat(doc.id()).startsWith("day:chunk-"); assertThat(original).contains(doc.text()); });
        assertThat(indexed.search("인정조사"))
            .anySatisfy(doc -> assertThat(doc.id()).startsWith("recognition:chunk-"));
    }
    @Test void rejectsPathEscapeAndAbsoluteTextPath() throws Exception {
        var doc = document("escape", "인정 절차", null, List.of());
        doc.put("textFile", "../outside.md");
        write("manifest.json", doc);
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasStackTraceContaining("escapes");
        doc.put("textFile", directory.resolve("outside.md").toString());
        write("manifest.json", doc);
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasStackTraceContaining("relative");
    }
    @Test void rejectsSymlinkEscapingTheCorpus() throws Exception {
        Path outside = Files.createTempFile("family-ai-outside-", ".txt");
        try {
            Files.writeString(outside, "범위 밖 자료", StandardCharsets.UTF_8);
            Files.createSymbolicLink(directory.resolve("escape.txt"), outside);
            var doc = document("escape", "등록 자료", null, List.of());
            doc.put("textFile", "escape.txt");
            write("manifest.json", doc);
            assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
                .hasStackTraceContaining("inside the knowledge directory");
        } finally { Files.deleteIfExists(outside); }
    }
    @Test void equalTitlesKeepSeparateDocumentIds() throws Exception {
        write("manifest.json", List.of(
            document("a", "돌봄 안내", "알파휴식 프로그램은 회복을 돕습니다.", List.of("알파휴식")),
            document("b", "돌봄 안내", "베타운동 프로그램은 체력 활동입니다.", List.of("베타운동"))));
        var indexed = new KnowledgeBase(json, directory);
        assertThat(indexed.search("알파휴식")).extracting(Models.Knowledge::id).containsExactly("a:chunk-1");
        assertThat(indexed.search("베타운동")).extracting(Models.Knowledge::id).containsExactly("b:chunk-1");
    }
    @Test void rejectsDuplicateIdsInsteadOfSilentlyReplacingSources() throws Exception {
        write("a.json", document("duplicate", "자료 하나", "알파휴식 안내입니다.", List.of()));
        write("b.json", document("duplicate", "자료 둘", "베타운동 안내입니다.", List.of()));
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Duplicate knowledge id");
    }
    @Test void findsMiddleAndEndOfLongDocumentAndDoesNotOnlyReadTheBeginning() throws Exception {
        String filler = "일반 안내 문단입니다. 등록된 자료의 내용을 확인하고 각 기관에 자세한 조건을 문의하세요. ";
        String middle = "특별수송차량의 예약번호는 지역 창구에서 확인합니다.";
        String end = "야간동행서비스는 사전 예약 여부를 확인해야 합니다.";
        String text = filler.repeat(40) + middle + "\n\n" + filler.repeat(40) + end;
        write("long.json", document("long-guide", "전체 이용 안내", text, List.of()));
        var indexed = new KnowledgeBase(json, directory);
        var middleHits = indexed.search("특별수송차량 예약번호");
        assertThat(middleHits).anySatisfy(hit -> assertThat(hit.text()).contains(middle));
        var endHits = indexed.search("야간동행서비스");
        assertThat(endHits).anySatisfy(hit -> assertThat(hit.text()).contains(end));
        assertThat(middleHits).allSatisfy(hit -> { assertThat(text).contains(hit.text()); assertThat(hit.text().length()).isLessThanOrEqualTo(480); });
    }
    @Test void indexIsBuiltOnceInsteadOfRereadingChangedFilesOnEveryQuestion() throws Exception {
        write("once.json", document("once", "안내", "알파휴식 예약 안내입니다.", List.of("알파휴식")));
        var indexed = new KnowledgeBase(json, directory);
        Files.delete(directory.resolve("once.json"));
        assertThat(indexed.search("알파휴식")).isNotEmpty();
    }
    @Test void invalidSourceHostAndOversizedTextFailClosed() throws Exception {
        var invalid = document("invalid", "자료", "일반 내용", List.of());
        invalid.put("sourceUrl", "https://www.nhis.or.kr.attacker.example/path");
        write("manifest.json", invalid);
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Unreviewed source host");
        invalid.put("sourceUrl", "https://www.mohw.go.kr/page");
        invalid.put("text", "가".repeat(500_001));
        write("manifest.json", invalid);
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Invalid knowledge text");
    }
    @Test void textAndTextFileCannotBothBeRegistered() throws Exception {
        var ambiguous = document("ambiguous", "자료", "본문입니다.", List.of());
        ambiguous.put("textFile", "another.txt");
        write("manifest.json", ambiguous);
        assertThatThrownBy(() -> new KnowledgeBase(json, directory)).isInstanceOf(IllegalStateException.class)
            .hasStackTraceContaining("exactly one");
    }
    private Map<String, Object> document(String id, String title, String text, List<String> keywords) {
        var result = new LinkedHashMap<String, Object>();
        result.put("id", id); result.put("title", title); result.put("category", "POLICY");
        if (text != null) result.put("text", text);
        result.put("sourceUrl", "https://www.nhis.or.kr/static/html/wbda/c/wbdac04.html");
        result.put("reviewedAt", "2026-10-24"); result.put("keywords", keywords);
        return result;
    }
    private void write(String filename, Object value) throws Exception {
        Files.writeString(directory.resolve(filename), json.writeValueAsString(value), StandardCharsets.UTF_8);
    }
}
