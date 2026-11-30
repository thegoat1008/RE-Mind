package com.remind.familyai;

import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.remind.familyai.Models.*;

/** Session-local demonstration board. No mutation is performed by chat or the model. */
public final class FamilyService {
    private static final String BOARD = FamilyService.class.getName() + ".board";
    private static final List<Member> MEMBERS = List.of(new Member("demo-me", "나"), new Member("demo-mom", "엄마"), new Member("demo-dad", "아빠"));
    private static final Set<String> KINDS = Set.of("EVENT", "CARE_NOTE", "DAY_CAREGIVER", "MANUAL_ITEM");
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int MAX_RECORDS = 200, MAX_CACHE = 128;
    private final Planner planner;
    private final KnowledgeBase knowledge;
    private final Clock clock;
    private final RagEvidenceGate ragGate = new RagEvidenceGate();

    public FamilyService(Planner planner, KnowledgeBase knowledge, Clock clock) {
        this.planner = planner;
        this.knowledge = knowledge;
        this.clock = clock.withZone(SEOUL);
    }

    public View view(HttpSession session) {
        synchronized (session) { return view(board(session)); }
    }

    public ChatResponse chat(HttpSession session, ChatRequest request) {
        synchronized (session) {
            Board board = board(session);
            validateRequest(request);
            ChatRequest normalized = new ChatRequest(request.requestId().toLowerCase(), request.message().strip(), request.selectedDate(), request.inputKind());
            Cached cached = board.requests.get(normalized.requestId());
            if (cached != null) {
                if (!cached.request.equals(normalized)) throw conflict("REQUEST_ID_REUSED", "같은 요청 ID의 내용이 달라졌습니다. 새 요청 ID로 보내 주세요.");
                return cached.response;
            }
            List<Knowledge> docs = knowledge.search(normalized.message());
            Context context = new Context(normalized.message(), normalized.inputKind(), normalized.selectedDate(), today(), "Asia/Seoul", "demo-me", MEMBERS,
                recent(board.entries, 30), recent(new ArrayList<>(board.caregivers.values()), 30), recent(board.manuals, 20), docs);
            // With no relevant evidence and no requested tool action, do not ask a model
            // to improvise a policy/legal answer from its training memory.
            boolean retrievalOnly = RagEvidenceGate.requestsKnowledge(normalized.message()) && docs.isEmpty()
                && !requestsAction(normalized.message());
            ModelPlan plan;
            if (retrievalOnly) plan = new ModelPlan("등록 자료에서 답변 근거를 찾지 못했어요.", List.of(), List.of());
            else {
                if (!planner.configured()) throw new Problem(503, "PROVIDER_NOT_CONFIGURED", "Gemini API 키 설정이 필요합니다.", false);
                plan = planner.plan(context);
            }
            validatePlan(plan, docs);
            RagEvidenceGate.Result grounded = ragGate.resolve(normalized.message(), docs, plan);
            List<Proposal> proposals = new ArrayList<>();
            for (ActionDraft raw : plan.actions()) {
                ActionDraft action = normalizeAction(raw, normalized, board);
                List<String> missing = missingFields(action);
                Proposal proposal = new Proposal(UUID.randomUUID().toString(), action, missing, board.version, normalized.message());
                proposals.add(proposal);
            }
            String reply = grounded.reply();
            if (!proposals.isEmpty() && !grounded.rag().status().equals("NOT_REQUESTED"))
                reply += " 일정·기록 초안이 있으면 별도로 확인해 주세요. 아직 저장하지 않았어요.";
            ChatResponse response = new ChatResponse(normalized.requestId(), reply, grounded.sources(), List.copyOf(proposals),
                retrievalOnly ? "retrieval" : planner.provider(), grounded.rag());
            for (Proposal proposal : proposals) putBounded(board.proposals, proposal.id(), new StoredProposal(proposal, normalized.inputKind()));
            putBounded(board.requests, normalized.requestId(), new Cached(normalized, response));
            return response;
        }
    }

    public ConfirmResponse confirm(HttpSession session, String id, ConfirmRequest request) {
        synchronized (session) {
            Board board = board(session);
            if (board.confirmed.containsKey(id)) return new ConfirmResponse(true, view(board));
            StoredProposal stored = board.proposals.get(id);
            if (stored == null) throw new Problem(404, "PROPOSAL_NOT_FOUND", "이 세션에서 찾을 수 없는 제안입니다. 다시 요청해 주세요.", false);
            validateForSave(board, stored.proposal, request);
            ensureCapacity(board, List.of(stored));
            apply(board, stored);
            board.version++;
            return new ConfirmResponse(false, view(board));
        }
    }

    /** All actions are validated before any writes; a successful batch advances the version once. */
    public ConfirmResponse confirmBatch(HttpSession session, String requestId, ConfirmRequest request) {
        synchronized (session) {
            Board board = board(session);
            if (board.confirmedBatches.containsKey(requestId)) return new ConfirmResponse(true, view(board));
            Cached cached = board.requests.get(requestId);
            if (cached == null) throw new Problem(404, "BATCH_NOT_FOUND", "이 세션에서 찾을 수 없는 요청입니다. 다시 요청해 주세요.", false);
            List<Proposal> proposals = cached.response.proposals();
            if (proposals.isEmpty()) throw new Problem(400, "EMPTY_BATCH", "저장할 제안이 없습니다.", false);
            if (proposals.stream().allMatch(p -> board.confirmed.containsKey(p.id()))) {
                putBounded(board.confirmedBatches, requestId, true);
                return new ConfirmResponse(true, view(board));
            }
            if (proposals.stream().anyMatch(p -> board.confirmed.containsKey(p.id()))) throw conflict("PARTIAL_BATCH", "일부 제안이 이미 저장되었습니다. 남은 내용을 새로 요청해 주세요.");
            List<StoredProposal> stored = new ArrayList<>();
            for (Proposal proposal : proposals) {
                validateForSave(board, proposal, request);
                StoredProposal item = board.proposals.get(proposal.id());
                if (item == null) throw conflict("PROPOSAL_EXPIRED", "오래된 제안입니다. 내용을 다시 요청해 주세요.");
                stored.add(item);
            }
            ensureCapacity(board, stored);
            stored.forEach(item -> apply(board, item));
            board.version++;
            putBounded(board.confirmedBatches, requestId, true);
            return new ConfirmResponse(false, view(board));
        }
    }

    private void validateRequest(ChatRequest r) {
        if (r == null || r.message() == null || r.message().isBlank() || r.message().length() > 2000 || r.inputKind() == null || !Set.of("TEXT", "VOICE").contains(r.inputKind()))
            throw new Problem(400, "INVALID_REQUEST", "내용과 입력 방식을 확인해 주세요.", false);
        try {
            if (!UUID.fromString(r.requestId()).toString().equalsIgnoreCase(r.requestId())) throw new IllegalArgumentException();
        } catch (RuntimeException e) { throw new Problem(400, "INVALID_REQUEST_ID", "요청 ID는 UUID여야 합니다.", false); }
        if (!validDate(r.selectedDate())) throw new Problem(400, "INVALID_DATE", "실제 존재하는 날짜를 YYYY-MM-DD로 입력해 주세요.", false);
    }

    private void validatePlan(ModelPlan plan, List<Knowledge> docs) {
        if (plan == null || plan.reply() == null || plan.reply().isBlank() || plan.reply().length() > 6000 || plan.actions() == null || plan.sourceIds() == null || plan.evidence() == null || plan.evidence().size() > 4 || plan.actions().size() > 5)
            throw badModel();
        Set<String> allowed = new HashSet<>(docs.stream().map(Knowledge::id).toList());
        if (plan.sourceIds().stream().anyMatch(id -> id == null || !allowed.contains(id))) throw badModel();
        var urls = Pattern.compile("https?://[^\\s)<>]+", Pattern.CASE_INSENSITIVE).matcher(plan.reply());
        while (urls.find()) {
            String url = urls.group();
            if (docs.stream().noneMatch(d -> d.sourceUrl().equals(url))) throw badModel();
        }
    }

    private static boolean requestsAction(String message) {
        return Pattern.compile("기록|남겨|일정|주\\s*보호자|설명서|캘린더|저장").matcher(message).find();
    }

    private ActionDraft normalizeAction(ActionDraft a, ChatRequest request, Board board) {
        if (a == null || a.kind() == null || !KINDS.contains(a.kind()) || a.evidenceIds() == null || a.evidenceIds().size() > 10 || a.evidenceIds().stream().anyMatch(java.util.Objects::isNull)) throw badModel();
        if (!explicitIntent(a.kind(), request.message())) throw badModel();
        String date = clean(a.date(), 10), time = clean(a.time(), 5), title = clean(a.title(), 100);
        String content = clean(a.content(), 2000), caregiver = clean(a.caregiverId(), 40);
        if (!date.isEmpty() && !validDate(date)) throw badModel();
        if (!time.isEmpty() && !validTime(time)) throw badModel();
        if (!caregiver.isEmpty() && MEMBERS.stream().noneMatch(m -> m.id().equals(caregiver))) throw badModel();
        if (!caregiver.isEmpty() && !caregiverMentioned(caregiver, request.message())) throw badModel();
        List<String> evidence = List.copyOf(a.evidenceIds());
        if (new HashSet<>(evidence).size() != evidence.size()) throw badModel();
        for (String id : evidence) {
            if (board.entries.stream().noneMatch(e -> e.id().equals(id) && e.kind().equals("CARE_NOTE"))) throw badModel();
        }
        if (!a.kind().equals("MANUAL_ITEM") && !evidence.isEmpty()) throw badModel();
        if (a.kind().equals("MANUAL_ITEM")) return new ActionDraft(a.kind(), "", "", "", content, "", evidence);
        // A selected calendar day is not evidence of an appointment date.
        if (!date.isEmpty() && !groundedDate(date, request.message())) {
            if (!(a.kind().equals("CARE_NOTE") && selectedDay(request.message()) && date.equals(request.selectedDate()))) date = "";
        }
        if (a.kind().equals("CARE_NOTE") && date.isEmpty() && selectedDay(request.message())) date = request.selectedDate();
        if (!time.isEmpty() && !groundedTime(time, request.message())) time = "";
        return new ActionDraft(a.kind(), date, a.kind().equals("EVENT") ? time : "", title, content, caregiver, evidence);
    }

    private List<String> missingFields(ActionDraft action) {
        List<String> missing = new ArrayList<>();
        if (!action.kind().equals("MANUAL_ITEM") && action.date().isEmpty()) missing.add("date");
        if (action.kind().equals("EVENT")) {
            if (action.time().isEmpty()) missing.add("time");
            if (action.title().isEmpty()) missing.add("title");
        }
        if (action.kind().equals("CARE_NOTE") || action.kind().equals("MANUAL_ITEM")) {
            if (action.content().isEmpty()) missing.add("content");
        }
        if (action.kind().equals("DAY_CAREGIVER") && action.caregiverId().isEmpty()) missing.add("caregiverId");
        if (action.kind().equals("MANUAL_ITEM") && action.evidenceIds().isEmpty()) missing.add("evidenceIds");
        return List.copyOf(missing);
    }

    private void validateForSave(Board board, Proposal proposal, ConfirmRequest request) {
        if (request == null || request.boardVersion() != board.version || proposal.boardVersion() != board.version)
            throw conflict("STALE_BOARD", "기록이 변경되었습니다. 최신 내용을 확인하고 제안을 다시 만들어 주세요.");
        if (!proposal.missingFields().isEmpty() || !missingFields(proposal.action()).isEmpty())
            throw new Problem(422, "INCOMPLETE_PROPOSAL", "빠진 내용을 포함한 완전한 문장으로 다시 요청해 주세요.", false);
        // Evidence must still exist at confirmation, and always refer to this family's saved observations.
        for (String id : proposal.action().evidenceIds()) {
            if (board.entries.stream().noneMatch(e -> e.id().equals(id) && e.kind().equals("CARE_NOTE"))) throw conflict("EVIDENCE_CHANGED", "근거 기록을 다시 확인해 주세요.");
        }
    }

    private void ensureCapacity(Board board, List<StoredProposal> proposals) {
        long addedEntries = proposals.stream().filter(s -> Set.of("EVENT", "CARE_NOTE").contains(s.proposal.action().kind())).count();
        long addedManuals = proposals.stream().filter(s -> s.proposal.action().kind().equals("MANUAL_ITEM")).count();
        long addedDays = proposals.stream().map(s -> s.proposal.action()).filter(a -> a.kind().equals("DAY_CAREGIVER") && !board.caregivers.containsKey(a.date())).map(ActionDraft::date).distinct().count();
        if (board.entries.size() + addedEntries > MAX_RECORDS || board.manuals.size() + addedManuals > MAX_RECORDS || board.caregivers.size() + addedDays > MAX_RECORDS)
            throw new Problem(409, "DEMO_LIMIT", "데모 저장 한도에 도달했습니다. 필요한 내용을 보관한 뒤 데모를 초기화해 주세요.", false);
        Set<String> assignmentDates = new HashSet<>();
        for (StoredProposal s : proposals) if (s.proposal.action().kind().equals("DAY_CAREGIVER") && !assignmentDates.add(s.proposal.action().date()))
            throw new Problem(422, "CONFLICTING_ASSIGNMENTS", "같은 날짜의 주 보호자는 한 명씩 확인해 주세요.", false);
    }

    private void apply(Board board, StoredProposal stored) {
        Proposal p = stored.proposal;
        ActionDraft a = p.action();
        String now = clock.instant().toString();
        switch (a.kind()) {
            case "EVENT", "CARE_NOTE" -> board.entries.add(new Entry(UUID.randomUUID().toString(), a.kind(), a.date(), a.time(), a.title(), a.content(), a.caregiverId(), "demo-me", now, p.sourceText(), stored.inputKind));
            case "DAY_CAREGIVER" -> board.caregivers.put(a.date(), new DayCaregiver(a.date(), a.caregiverId(), "demo-me", now, p.sourceText()));
            case "MANUAL_ITEM" -> board.manuals.add(new ManualItem(UUID.randomUUID().toString(), a.content(), a.evidenceIds(), "demo-me", now));
            default -> throw new IllegalStateException("validated kind");
        }
        putBounded(board.confirmed, p.id(), true);
    }

    private boolean groundedDate(String date, String message) {
        if (Pattern.compile("(?<!\\d)" + Pattern.quote(date) + "(?!\\d)").matcher(message).find()) return true;
        LocalDate day = LocalDate.parse(date), now = LocalDate.now(clock);
        if (Pattern.compile("(?<!\\d)" + day.getYear() + "년\\s*0?" + day.getMonthValue() + "월\\s*0?" + day.getDayOfMonth() + "일").matcher(message).find()) return true;
        return (message.contains("오늘") && day.equals(now)) || (message.contains("내일") && day.equals(now.plusDays(1))) || (message.contains("모레") && day.equals(now.plusDays(2)));
    }
    private boolean groundedTime(String time, String message) {
        if (Pattern.compile("(?<!\\d)" + Pattern.quote(time) + "(?!\\d)").matcher(message).find()) return true;
        LocalTime t = LocalTime.parse(time);
        String minute = t.getMinute() == 0 ? "(?:\\s*0분|\\s*정각)?" : "\\s*" + t.getMinute() + "분";
        if (t.getMinute() == 30) minute = "(?:\\s*30분|\\s*반)";
        int twelveHour = t.getHour() % 12 == 0 ? 12 : t.getHour() % 12;
        String period = t.getHour() < 12 ? "오전" : "오후";
        return Pattern.compile(period + "\\s*" + twelveHour + "시" + minute + "(?!\\s*\\d|\\s*반|분)").matcher(message).find();
    }
    private static boolean explicitIntent(String kind, String message) {
        // A model must not transform ordinary conversation into a write proposal.
        if (Pattern.compile("말고|말아|하지\\s*마|(?<![가-힣])안\\s*해|취소|삭제|수정|아니라|아니고|등록하지|저장하지").matcher(message).find()) return false;
        return switch (kind) {
            case "EVENT" -> message.contains("일정") && (message.contains("등록") || message.contains("추가") || message.contains("잡아") || message.contains("넣어"));
            case "CARE_NOTE" -> message.contains("기록") && (message.contains(":") || message.contains("남겨") || message.contains("저장") || message.contains("기록해"));
            case "DAY_CAREGIVER" -> message.contains("주 보호자") || message.contains("주보호자");
            case "MANUAL_ITEM" -> message.contains("설명서") && (message.contains("후보") || message.contains("만들") || message.contains("정리") || message.contains("추가"));
            default -> false;
        };
    }
    private static boolean selectedDay(String text) { return text.contains("선택한 날") || text.contains("선택 날짜") || text.contains("선택한 날짜"); }
    private static boolean caregiverMentioned(String id, String message) {
        return message.contains(id) || switch (id) {
            case "demo-mom" -> message.contains("엄마");
            case "demo-dad" -> message.contains("아빠");
            case "demo-me" -> message.contains("내가") || message.contains("주 보호자 나") || message.contains("주 보호자는 나");
            default -> false;
        };
    }
    private static boolean validDate(String text) {
        try { return text != null && text.matches("\\d{4}-\\d{2}-\\d{2}") && LocalDate.parse(text).getYear() >= 1900 && LocalDate.parse(text).getYear() <= 2100; }
        catch (DateTimeParseException e) { return false; }
    }
    private static boolean validTime(String text) {
        try { return text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d") && LocalTime.parse(text) != null; }
        catch (DateTimeParseException e) { return false; }
    }
    private static String clean(String value, int max) { if (value == null || value.length() > max) throw badModel(); return value.strip(); }
    private static Problem badModel() { return new Problem(502, "INVALID_MODEL_RESPONSE", "AI 응답의 날짜·담당자·근거 형식을 확인하지 못했습니다. 내용을 구체적으로 다시 요청해 주세요.", true); }
    private static Problem conflict(String code, String text) { return new Problem(409, code, text, false); }
    private String today() { return LocalDate.now(clock).toString(); }
    private Board board(HttpSession session) { Board b = (Board) session.getAttribute(BOARD); if (b == null) { b = new Board(); session.setAttribute(BOARD, b); } return b; }
    private View view(Board b) {
        return new View(planner.provider(), planner.configured(), today(), b.familyId, "할머니 (가상 가족)", "demo-me", MEMBERS, List.copyOf(b.entries), List.copyOf(b.caregivers.values()), List.copyOf(b.manuals), b.version,
            "로컬 검토용 가상 가족입니다. 같은 브라우저 세션 안에서만 저장되며 실제 가족 계정 공유·영구 저장은 구현하지 않았습니다. 실제 건강·개인정보를 입력하지 마세요.");
    }
    private static <K,V> void putBounded(LinkedHashMap<K,V> map, K key, V value) { map.put(key, value); while (map.size() > MAX_CACHE) map.remove(map.keySet().iterator().next()); }
    private static <T> List<T> recent(List<T> values, int maximum) { return List.copyOf(values.subList(Math.max(0, values.size() - maximum), values.size())); }
    private record Cached(ChatRequest request, ChatResponse response) { }
    private record StoredProposal(Proposal proposal, String inputKind) { }
    private static final class Board {
        final String familyId = UUID.randomUUID().toString();
        long version;
        final List<Entry> entries = new ArrayList<>();
        final LinkedHashMap<String, DayCaregiver> caregivers = new LinkedHashMap<>();
        final List<ManualItem> manuals = new ArrayList<>();
        final LinkedHashMap<String, Cached> requests = new LinkedHashMap<>();
        final LinkedHashMap<String, StoredProposal> proposals = new LinkedHashMap<>();
        final LinkedHashMap<String, Boolean> confirmed = new LinkedHashMap<>(), confirmedBatches = new LinkedHashMap<>();
    }
}
