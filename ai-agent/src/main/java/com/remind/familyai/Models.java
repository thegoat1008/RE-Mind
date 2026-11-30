package com.remind.familyai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The AI proposes structured data. Only Java's confirmation path writes a record. */
public final class Models {
    private Models() { }
    public record Member(String id, String name) { }
    public record Entry(String id, String kind, String date, String time, String title,
                        String content, String caregiverId, String authorId,
                        String createdAt, String sourceText, String inputKind) { }
    public record DayCaregiver(String date, String caregiverId, String assignedBy,
                               String assignedAt, String sourceText) { }
    public record ManualItem(String id, String text, List<String> sourceEntryIds,
                             String confirmedBy, String confirmedAt) { }
    public record Knowledge(String id, String title, String category, String text,
                            String sourceUrl, String reviewedAt, List<String> keywords) { }
    public record Source(String id, String title, String text, String sourceUrl, String reviewedAt) { }
    public record ChatRequest(
        @NotBlank @Pattern(regexp="[0-9a-fA-F-]{36}") String requestId,
        @NotBlank @Size(max=2000) String message,
        @NotBlank @Pattern(regexp="\\d{4}-\\d{2}-\\d{2}") String selectedDate,
        @NotBlank @Pattern(regexp="TEXT|VOICE") String inputKind) { }
    /** Empty strings mean unknown. Missing values must not be silently invented. */
    public record ActionDraft(String kind, String date, String time, String title,
                              String content, String caregiverId, List<String> evidenceIds) { }
    public record Evidence(String chunkId, String quote) { }
    public record ModelPlan(String reply, List<String> sourceIds, List<ActionDraft> actions, List<Evidence> evidence) {
        public ModelPlan(String reply, List<String> sourceIds, List<ActionDraft> actions) {
            this(reply, sourceIds, actions, List.of());
        }
    }
    public record Proposal(String id, ActionDraft action, List<String> missingFields,
                            long boardVersion, String sourceText) { }
    public record RagInfo(String status, String method, int retrievedChunks) { }
    public record ChatResponse(String requestId, String reply, List<Source> sources,
                               List<Proposal> proposals, String provider, RagInfo rag) {
        public ChatResponse(String requestId, String reply, List<Source> sources, List<Proposal> proposals, String provider) {
            this(requestId, reply, sources, proposals, provider, new RagInfo("NOT_REQUESTED", "", 0));
        }
    }
    public record View(String provider, boolean configured, String today, String familyId,
                       String recipientName, String actorId, List<Member> members,
                       List<Entry> entries, List<DayCaregiver> dayCaregivers,
                       List<ManualItem> manualItems, long boardVersion, String notice) { }
    public record ConfirmRequest(long boardVersion) { }
    public record ConfirmResponse(boolean alreadyConfirmed, View state) { }
    public record Context(String message, String inputKind, String selectedDate,
                          String today, String timezone, String actorId,
                          List<Member> members, List<Entry> entries,
                          List<DayCaregiver> dayCaregivers, List<ManualItem> manualItems,
                          List<Knowledge> knowledge) { }
    public record Error(String code, String message, boolean retryable) { }
}
