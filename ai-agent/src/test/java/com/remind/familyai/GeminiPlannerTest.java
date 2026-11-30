package com.remind.familyai;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

/** Local HTTP contract tests. No API key or external model is used. */
class GeminiPlannerTest {
    final JsonMapper json = JsonMapper.builder().build();
    HttpServer server;
    GeminiPlanner planner;
    int status = 200;
    String response;
    final AtomicReference<String> sent = new AtomicReference<>();
    final AtomicReference<String> keyHeader = new AtomicReference<>();
    @BeforeEach void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/models/test:generateContent", exchange -> {
            sent.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            keyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            byte[] data = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, data.length);
            exchange.getResponseBody().write(data); exchange.close();
        });
        server.start();
        planner = new GeminiPlanner(HttpClient.newHttpClient(), json,
            URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"), "fake-test-key", "test", Duration.ofSeconds(2));
    }
    @AfterEach void stop() { server.stop(0); }
    Models.Context context() {
        return new Models.Context("선택한 날 기록: 산책을 좋아하셨어요", "TEXT", "2026-10-24", "2026-10-24", "Asia/Seoul",
            "demo-me", List.of(new Models.Member("demo-me", "나")), List.of(), List.of(), List.of(), List.of());
    }
    String envelope(String text, String finish) {
        return json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", finish,
            "content", Map.of("parts", List.of(Map.of("text", text)))))));
    }
    @Test void structuredPlanUsesCurrentResponseFormatAndSecretHeaderOnly() {
        response = envelope("{\"reply\":\"초안을 확인해 주세요.\",\"sourceIds\":[],\"actions\":[],\"evidence\":[]}", "STOP");
        assertThat(planner.plan(context()).reply()).contains("초안");
        assertThat(sent.get()).contains("responseFormat", "application/json", "schema", "evidence", "chunkId", "quote").doesNotContain("fake-test-key");
        assertThat(keyHeader.get()).isEqualTo("fake-test-key");
    }
    @Test void thoughtPartsAreExcludedFromVisibleResult() {
        response = json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", "STOP", "content",
            Map.of("parts", List.of(Map.of("thought", true, "text", "private reasoning"),
                Map.of("text", "{\"reply\":\"듣고 있어요.\",\"sourceIds\":[],\"actions\":[],\"evidence\":[]}")))))));
        assertThat(planner.plan(context()).reply()).isEqualTo("듣고 있어요.");
    }
    @Test void truncatedOrBlockedOutputNeverBecomesSaveableDraft() {
        response = envelope("{\"reply\":\"saved\"}", "MAX_TOKENS");
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOf(Problem.class);
        response = "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}";
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOf(Problem.class);
    }
    @Test void malformedJsonIsRejected() {
        response = envelope("not JSON", "STOP");
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOf(Problem.class);
    }
    @Test void missingEvidenceContractIsRejectedEvenIfReplyLooksValid() {
        response = envelope("{\"reply\":\"지원금을 받을 수 있어요\",\"sourceIds\":[],\"actions\":[]}", "STOP");
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOf(Problem.class);
    }
    @Test void quotaAndAuthenticationFailuresAreHonestAndSanitized() {
        status = 429; response = "private upstream response";
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOfSatisfying(Problem.class, p -> {
            assertThat(p.code()).isEqualTo("GEMINI_LIMIT");
            assertThat(p.getMessage()).doesNotContain("private");
        });
        status = 403;
        assertThatThrownBy(() -> planner.plan(context())).isInstanceOfSatisfying(Problem.class,
            p -> assertThat(p.code()).isEqualTo("GEMINI_CONFIGURATION"));
    }
    @Test void absentKeyFailsWithoutNetworkOrSilentDemoFallback() {
        GeminiPlanner empty = new GeminiPlanner(HttpClient.newHttpClient(), json, URI.create("http://127.0.0.1:1/"), "", "test", Duration.ofSeconds(1));
        assertThatThrownBy(() -> empty.plan(context())).isInstanceOfSatisfying(Problem.class,
            p -> assertThat(p.code()).isEqualTo("GEMINI_NOT_CONFIGURED"));
        assertThat(sent.get()).isNull();
    }
}
