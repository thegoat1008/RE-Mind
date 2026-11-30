package com.remind.familyai;

import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** An index of registered text, built once. BM25 words plus Korean character n-grams; no embedding API. */
public final class KnowledgeBase {
    private static final Set<String> ALLOWED_HOSTS = Set.of("www.nhis.or.kr", "www.law.go.kr",
        "www.mohw.go.kr", "www.nid.or.kr", "www.easylaw.go.kr");
    private static final int MAX_DOCUMENTS = 500;
    private static final int MAX_FILE_BYTES = 2_000_000;
    private static final int MAX_TOTAL_BYTES = 20_000_000;
    private static final int MAX_TEXT_CHARS = 500_000;
    private static final int MAX_CHUNKS = 10_000;
    private static final int CHUNK_SIZE = 480;
    private static final int OVERLAP = 100;
    private static final Set<String> STOP_WORDS = Set.of("지원", "비용", "대상", "절차", "신청", "기관", "확인",
        "상담", "제도", "도움", "요건", "여부", "자료", "내용", "이용", "안내", "최신", "지급", "조건", "금액",
        "무엇", "어떻게", "알려줘", "알려주세요", "뭔가요", "있나요", "있습니다", "합니다", "하세요", "그리고",
        "하는", "위한", "대한", "있는", "등에", "따라", "있으며", "해야", "받을", "우리", "현재", "가족");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern PARTICLE = Pattern.compile("(?:인가요|일까요|에서|으로|부터|까지|에게|한테|은|는|을|를|이|가|에|와|과|도|로|의)$");
    private final List<Chunk> chunks;
    private final Map<String, Integer> wordDf;
    private final Map<String, Integer> gramDf;
    private final double averageWords;
    private final double averageGrams;

    /** The bundled data consists of reviewed summaries, not verbatim official documents. */
    public KnowledgeBase(JsonMapper json) {
        this(loadBundled(json));
    }

    /** All JSON manifests under directory are indexed; textFile reads a registered UTF-8 .txt/.md file inside it. */
    public KnowledgeBase(JsonMapper json, Path directory) {
        this(loadDirectory(json, directory));
    }

    private KnowledgeBase(List<DocumentSpec> documents) {
        List<Chunk> built = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (DocumentSpec document : documents) {
            validate(document);
            if (!ids.add(document.id())) throw new IllegalStateException("Duplicate knowledge id: " + document.id());
            List<int[]> spans = split(document.text());
            for (int i = 0; i < spans.size(); i++) {
                int[] span = spans.get(i);
                var excerpt = new Models.Knowledge(document.id() + ":chunk-" + (i + 1), document.title(),
                    document.category(), document.text().substring(span[0], span[1]), document.sourceUrl(),
                    document.reviewedAt(), List.copyOf(document.keywords()));
                String metadata = document.title() + " " + String.join(" ", document.keywords());
                built.add(new Chunk(document.id(), span[0], span[1], excerpt, frequencies(words(excerpt.text())),
                    frequencies(grams(excerpt.text())), frequencies(words(metadata)), spans.size()));
                if (built.size() > MAX_CHUNKS) throw new IllegalStateException("Knowledge chunk limit exceeded");
            }
        }
        chunks = List.copyOf(built);
        wordDf = documentFrequencies(chunks, false);
        gramDf = documentFrequencies(chunks, true);
        averageWords = Math.max(1, chunks.stream().mapToInt(c -> count(c.words())).average().orElse(1));
        averageGrams = Math.max(1, chunks.stream().mapToInt(c -> count(c.grams())).average().orElse(1));
    }

    /** Returns at most four exact registered text excerpts. No match is a valid result. */
    public List<Models.Knowledge> search(String query) {
        if (query == null || query.isBlank()) return List.of();
        String expanded = expand(query.length() > 4000 ? query.substring(0, 4000) : query);
        Set<String> queryWords = new HashSet<>(words(expanded));
        Set<String> queryGrams = new HashSet<>(grams(expanded));
        String compactQuery = compact(expanded);
        List<Scored> ranked = new ArrayList<>();
        for (Chunk chunk : chunks) {
            long exact = queryWords.stream().filter(chunk.words()::containsKey).count();
            long gramMatches = queryGrams.stream().filter(chunk.grams()::containsKey).count();
            boolean keyword = chunk.knowledge().keywords().stream().map(KnowledgeBase::compact)
                .anyMatch(k -> k.length() >= 3 && compactQuery.contains(k));
            boolean headline = queryWords.stream().anyMatch(w -> w.length() >= 3 && chunk.metadata().containsKey(w));
            // Metadata can identify a short summary, but cannot make every part of a long document relevant.
            boolean metadataMatch = chunk.documentChunks() == 1 && (keyword || headline);
            double gramCoverage = gramMatches / (double) Math.max(1, queryGrams.size());
            if (exact == 0 && !metadataMatch && !(gramMatches >= 3 && gramCoverage >= 0.22)) continue;
            double score = bm25(queryWords, chunk.words(), wordDf, averageWords)
                + 0.45 * bm25(queryGrams, chunk.grams(), gramDf, averageGrams)
                + 0.12 * bm25(queryWords, chunk.metadata(), wordDf, averageWords)
                + (metadataMatch ? 0.9 : 0);
            if (score > 0) ranked.add(new Scored(chunk, score));
        }
        ranked.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparing(s -> s.chunk().knowledge().id()));
        List<Models.Knowledge> result = new ArrayList<>();
        Map<String, Integer> perDocument = new HashMap<>();
        for (Scored item : ranked) {
            Chunk chunk = item.chunk();
            if (perDocument.getOrDefault(chunk.documentId(), 0) >= 2) continue;
            result.add(chunk.knowledge());
            perDocument.merge(chunk.documentId(), 1, Integer::sum);
            if (result.size() == 4) break;
        }
        return List.copyOf(result);
    }

    private double bm25(Set<String> query, Map<String, Integer> tf, Map<String, Integer> df, double average) {
        double score = 0;
        int length = count(tf);
        for (String term : query) {
            int frequency = tf.getOrDefault(term, 0);
            if (frequency == 0) continue;
            double idf = Math.log(1 + (chunks.size() - df.getOrDefault(term, 0) + 0.5) / (df.getOrDefault(term, 0) + 0.5));
            score += idf * frequency * 2.2 / (frequency + 1.2 * (0.25 + 0.75 * length / average));
        }
        return score;
    }

    private static String expand(String query) {
        String compact = compact(query);
        StringBuilder expanded = new StringBuilder(query);
        boolean care = compact.matches(".*(돌보|돌봄|간병|치매|장기요양|가족요양).*" );
        boolean money = compact.matches(".*(비용|돈|수당|지원금|경제|부담|지원받|나라에서|정부).*" );
        if (care && money) expanded.append(" 돌봄비용 경제적지원 지원제도");
        if (compact.contains("가족요양비") || (care && money && compact.matches(".*(가족|엄마|어머니|아빠|아버지|할머니|할아버지).*")))
            expanded.append(" 가족요양비 가족돌봄수당");
        if (care && compact.matches(".*(낮.*맡|맡길|주간|낮동안).*")) expanded.append(" 주간보호 주야간보호");
        if (care && compact.matches(".*(집으로.*[오와]|방문.*도움|집에서).*")) expanded.append(" 방문요양 재가급여");
        if (compact.matches(".*(장기요양.*신청|등급.*[받신]|인정.*신청).*")) expanded.append(" 인정신청 신청절차 장기요양");
        return expanded.toString();
    }

    private static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        var matcher = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String word = matcher.group();
            String stripped = PARTICLE.matcher(word).replaceFirst("");
            if (stripped.length() >= 2) word = stripped;
            if (word.length() >= 2 && !STOP_WORDS.contains(word)) words.add(word);
        }
        return words;
    }
    private static List<String> grams(String text) {
        List<String> result = new ArrayList<>();
        for (String word : words(text)) {
            if (!word.matches("[가-힣]+")) continue;
            for (int i = 0; i + 2 <= word.length(); i++) result.add(word.substring(i, i + 2));
        }
        return result;
    }
    private static String compact(String text) { return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
    private static Map<String, Integer> frequencies(List<String> terms) {
        Map<String, Integer> counts = new HashMap<>();
        terms.forEach(term -> counts.merge(term, 1, Integer::sum));
        return Map.copyOf(counts);
    }
    private static int count(Map<String, Integer> frequencies) { return frequencies.values().stream().mapToInt(Integer::intValue).sum(); }
    private static Map<String, Integer> documentFrequencies(List<Chunk> chunks, boolean grams) {
        Map<String, Integer> result = new HashMap<>();
        for (Chunk chunk : chunks) (grams ? chunk.grams() : chunk.words()).keySet().forEach(term -> result.merge(term, 1, Integer::sum));
        return Map.copyOf(result);
    }

    private static List<int[]> split(String text) {
        List<int[]> spans = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            while (start < text.length() && Character.isWhitespace(text.charAt(start))) start++;
            if (start >= text.length()) break;
            int end = Math.min(text.length(), start + CHUNK_SIZE);
            if (end < text.length()) {
                int paragraph = text.lastIndexOf("\n\n", end);
                int sentence = text.lastIndexOf(". ", end);
                int boundary = Math.max(paragraph, sentence < 0 ? -1 : sentence + 1);
                if (boundary >= start + CHUNK_SIZE / 2) end = boundary;
                else {
                    int space = text.lastIndexOf(' ', end);
                    if (space > start + CHUNK_SIZE / 2) end = space;
                }
            }
            int trimmedEnd = end;
            while (trimmedEnd > start && Character.isWhitespace(text.charAt(trimmedEnd - 1))) trimmedEnd--;
            spans.add(new int[] {start, trimmedEnd});
            if (end == text.length()) break;
            int next = Math.max(start + 1, end - OVERLAP);
            // Retain an overlap without cutting a word when a nearby boundary is available.
            int floor = Math.max(start + 1, next - 40);
            while (next > floor && !Character.isWhitespace(text.charAt(next - 1))) next--;
            start = next;
        }
        return spans;
    }

    private static List<DocumentSpec> loadBundled(JsonMapper json) {
        try (InputStream input = KnowledgeBase.class.getResourceAsStream("/knowledge.json")) {
            if (input == null) throw new IllegalStateException("knowledge.json is missing");
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) throw new IllegalStateException("Knowledge manifest is too large");
            return parse(json, bytes, null);
        } catch (Exception error) { throw new IllegalStateException("Cannot load registered knowledge", error); }
    }
    private static List<DocumentSpec> loadDirectory(JsonMapper json, Path directory) {
        try {
            Path root = directory.toRealPath();
            if (!Files.isDirectory(root)) throw new IllegalStateException("Knowledge directory is missing");
            List<Path> manifests;
            try (var paths = Files.walk(root)) {
                manifests = paths.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted().limit(MAX_DOCUMENTS + 1L).toList();
            }
            if (manifests.isEmpty() || manifests.size() > MAX_DOCUMENTS) throw new IllegalStateException("Knowledge manifest count is invalid");
            List<DocumentSpec> documents = new ArrayList<>();
            long totalBytes = 0;
            for (Path manifest : manifests) {
                Path real = manifest.toRealPath();
                if (!real.startsWith(root) || Files.isSymbolicLink(manifest) || !Files.isRegularFile(real))
                    throw new IllegalStateException("Knowledge manifest must be a regular file inside the directory");
                if (Files.size(real) > MAX_FILE_BYTES) throw new IllegalStateException("Knowledge manifest is too large");
                byte[] bytes = Files.readAllBytes(real);
                List<DocumentSpec> loaded = parse(json, bytes, root);
                totalBytes += bytes.length;
                for (DocumentSpec doc : loaded) totalBytes += doc.text() == null ? 0 : doc.text().getBytes(StandardCharsets.UTF_8).length;
                if (totalBytes > MAX_TOTAL_BYTES) throw new IllegalStateException("Knowledge corpus size limit exceeded");
                documents.addAll(loaded);
                if (documents.size() > MAX_DOCUMENTS) throw new IllegalStateException("Knowledge document count limit exceeded");
            }
            return List.copyOf(documents);
        } catch (Exception error) { throw new IllegalStateException("Cannot load knowledge directory", error); }
    }
    private static List<DocumentSpec> parse(JsonMapper json, byte[] bytes, Path root) throws Exception {
        JsonNode node = json.readTree(bytes);
        List<DocumentSpec> documents;
        if (node.isArray()) documents = List.of(json.treeToValue(node, DocumentSpec[].class));
        else if (node.isObject()) documents = List.of(json.treeToValue(node, DocumentSpec.class));
        else throw new IllegalStateException("Manifest must contain a document or an array of documents");
        if (documents.size() > MAX_DOCUMENTS) throw new IllegalStateException("Knowledge document count limit exceeded");
        List<DocumentSpec> resolved = new ArrayList<>();
        for (DocumentSpec doc : documents) {
            boolean hasText = doc.text() != null && !doc.text().isBlank();
            boolean hasFile = doc.textFile() != null && !doc.textFile().isBlank();
            if (hasText == hasFile) throw new IllegalStateException("Register exactly one of text or textFile");
            if (hasFile) {
                if (root == null) throw new IllegalStateException("Bundled textFile references are not supported");
                Path relative = Path.of(doc.textFile());
                if (relative.isAbsolute()) throw new IllegalStateException("textFile must be relative");
                Path file = root.resolve(relative).normalize();
                if (!file.startsWith(root)) throw new IllegalStateException("textFile escapes the knowledge directory");
                Path real = file.toRealPath();
                String name = real.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!real.startsWith(root) || !Files.isRegularFile(real) || (!name.endsWith(".txt") && !name.endsWith(".md")))
                    throw new IllegalStateException("textFile must be a .txt or .md file inside the knowledge directory");
                if (Files.size(real) > MAX_FILE_BYTES) throw new IllegalStateException("Knowledge text file is too large");
                doc = new DocumentSpec(doc.id(), doc.title(), doc.category(), Files.readString(real, StandardCharsets.UTF_8),
                    doc.sourceUrl(), doc.reviewedAt(), doc.keywords(), null);
            }
            resolved.add(doc);
        }
        return resolved;
    }
    private static void validate(DocumentSpec doc) {
        if (doc.id() == null || !doc.id().matches("[A-Za-z0-9][A-Za-z0-9_-]{0,79}")) throw new IllegalStateException("Invalid knowledge id");
        if (doc.title() == null || doc.title().isBlank() || doc.title().length() > 200) throw new IllegalStateException("Invalid knowledge title");
        if (doc.category() == null || !doc.category().matches("[A-Z_]{2,30}")) throw new IllegalStateException("Invalid knowledge category");
        if (doc.text() == null || doc.text().isBlank() || doc.text().length() > MAX_TEXT_CHARS) throw new IllegalStateException("Invalid knowledge text");
        if (doc.keywords() == null || doc.keywords().size() > 50 || doc.keywords().stream().anyMatch(k -> k == null || k.isBlank() || k.length() > 100))
            throw new IllegalStateException("Invalid knowledge keywords");
        URI source = URI.create(doc.sourceUrl());
        if (!"https".equals(source.getScheme()) || !ALLOWED_HOSTS.contains(source.getHost()) || source.getUserInfo() != null
            || (source.getPort() != -1 && source.getPort() != 443)) throw new IllegalStateException("Unreviewed source host");
        LocalDate.parse(doc.reviewedAt());
    }

    private record DocumentSpec(String id, String title, String category, String text, String sourceUrl,
                                String reviewedAt, List<String> keywords, String textFile) { }
    private record Chunk(String documentId, int start, int end, Models.Knowledge knowledge,
                         Map<String, Integer> words, Map<String, Integer> grams, Map<String, Integer> metadata,
                         int documentChunks) { }
    private record Scored(Chunk chunk, double score) { }
}
