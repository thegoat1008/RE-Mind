package com.remind.familyai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Offline command demo, not a language model. Commands deliberately use explicit dates and times. */
public final class DemoPlanner implements Planner {
    private static final Pattern DATE = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b");
    private static final Pattern TIME = Pattern.compile("\\b(?:[01]\\d|2[0-3]):[0-5]\\d\\b");

    @Override public Models.ModelPlan plan(Models.Context c) {
        String message = c.message();
        if (ambiguous(message)) return new Models.ModelPlan("오프라인 데모는 부정·취소·수정 의도를 안전하게 해석하지 못해요. 저장할 최종 내용을 날짜와 시간까지 포함한 새 문장으로 보내 주세요. 아직 저장하지 않았습니다.", List.of(), List.of());
        List<Models.ActionDraft> actions = new ArrayList<>();
        for (String line : message.split("\\R")) {
            String date = first(DATE, line), time = first(TIME, line);
            boolean note = line.contains("기록:"), event = line.contains("일정") && (line.contains("등록") || line.contains("추가")), assign = line.contains("주 보호자");
            if ((note ? 1 : 0) + (event ? 1 : 0) + (assign ? 1 : 0) > 1 || DATE.matcher(line).results().count() > 1)
                return new Models.ModelPlan("오프라인 데모에서는 한 줄에 한 작업씩, 각 줄에 날짜를 적어 주세요. 아직 저장하지 않았습니다.", List.of(), List.of());
            if (note) {
                String content = line.substring(line.indexOf("기록:") + 3).strip();
                if (date.isEmpty() && selectedDay(line)) date = c.selectedDate();
                actions.add(new Models.ActionDraft("CARE_NOTE", date, "", "돌봄 기록", content, "", List.of()));
            }
            if (event) {
                String title = line.contains("병원") ? "병원 방문" : line.contains("산책") ? "산책" : "";
                actions.add(new Models.ActionDraft("EVENT", date, time, title, "", caregiver(line), List.of()));
            }
            if (assign) actions.add(new Models.ActionDraft("DAY_CAREGIVER", date, "", "", "", caregiver(line), List.of()));
        }
        if (message.contains("설명서") && (message.contains("후보") || message.contains("만들"))) {
            List<Models.Entry> notes = c.entries().stream().filter(e -> e.kind().equals("CARE_NOTE")).toList();
            if (notes.isEmpty()) {
                return new Models.ModelPlan("먼저 실제 관찰 내용을 돌봄 기록으로 저장해 주세요. 설명서 후보에는 그 기록을 근거로 연결합니다.", List.of(), List.of());
            }
            Models.Entry note = notes.get(notes.size() - 1);
            actions.add(new Models.ActionDraft("MANUAL_ITEM", "", "", "", "가족이 남긴 관찰: " + note.content(), "", List.of(note.id())));
        }
        String reply;
        if (!actions.isEmpty()) reply = "아직 저장하지 않았어요. 원문, 날짜, 작성자와 주 보호자를 확인한 뒤 저장을 눌러 주세요. 설명서 후보는 가족의 관찰이며 의학적 사실이나 인과관계를 뜻하지 않습니다.";
        else if (RagEvidenceGate.requestsKnowledge(message) && !c.knowledge().isEmpty())
            reply = "등록된 요약자료에서 관련 내용을 검색했어요. 근거 문장이 자료에 있는지 서버가 확인한 뒤 보여드립니다.";
        else reply = "오프라인 명령 데모예요. ‘2026-10-24 기록: 산책 후 편안해 보였어요’, ‘2026-10-25 15:00 병원 일정 등록’, ‘2026-10-25 주 보호자 엄마’, ‘설명서 후보 만들어줘’를 사용할 수 있어요. 자유로운 대화는 Gemini 설정 후 확인할 수 있습니다. 현재 자료에 없는 정책·법률 질문은 답을 확정하지 않습니다.";
        // Offline retrieval is deterministic. It does not simulate Gemini reasoning or claim model accuracy.
        List<Models.Knowledge> relevant = RagEvidenceGate.requestsKnowledge(message)
            ? c.knowledge().stream().filter(doc -> doc.text().length() >= 20 && doc.text().length() <= 600).limit(2).toList()
            : List.of();
        return new Models.ModelPlan(reply, relevant.stream().map(Models.Knowledge::id).toList(), actions,
            relevant.stream().map(doc -> new Models.Evidence(doc.id(), doc.text())).toList());
    }
    private static String first(Pattern pattern, String text) {
        var matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group() : "";
    }
    private static boolean selectedDay(String message) {
        return message.contains("선택한 날") || message.contains("선택 날짜") || message.contains("선택한 날짜");
    }
    private static String caregiver(String message) {
        if (message.contains("엄마")) return "demo-mom";
        if (message.contains("아빠")) return "demo-dad";
        if (message.contains("주 보호자 나") || message.contains("내가") || message.contains("demo-me")) return "demo-me";
        return "";
    }
    private static boolean ambiguous(String message) {
        return Pattern.compile("말고|말아|하지\\s*마|(?<![가-힣])안\\s*해|취소|삭제|수정|아니라|아니고|등록하지|저장하지").matcher(message).find();
    }
    @Override public String provider() { return "demo"; }
    @Override public boolean configured() { return true; }
}
