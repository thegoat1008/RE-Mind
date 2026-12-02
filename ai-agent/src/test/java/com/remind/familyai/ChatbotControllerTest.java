package com.remind.familyai;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChatbotControllerTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private StubGateway gateway;
    private MockMvc mvc;

    @BeforeEach void setup() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-24T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        gateway = new StubGateway();
        ChatbotService service = new ChatbotService(gateway, new KnowledgeBase(json), clock);
        mvc = MockMvcBuilders.standaloneSetup(new ChatbotController(service, clock))
            .setControllerAdvice(new ProblemAdvice()).build();
    }

    @Test void configDoesNotClaimLiveCallWithoutVerificationOrExposeKey() throws Exception {
        mvc.perform(get("/api/chatbot/config")).andExpect(status().isOk())
            .andExpect(jsonPath("$.provider").value("gemini"))
            .andExpect(jsonPath("$.model").value("test-stub"))
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.liveVerified").value(false))
            .andExpect(jsonPath("$.lastVerifiedAt").isEmpty())
            .andExpect(jsonPath("$.key").doesNotExist());
    }

    @Test void chatConversationRefreshAndResetAreChatOnly() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("other.app", "preserve");
        mvc.perform(post("/api/chatbot/chat").session(session).contentType("application/json").content(body()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.reply").value("가상 응답"))
            .andExpect(jsonPath("$.historySize").value(2))
            .andExpect(jsonPath("$.proposals").doesNotExist())
            .andExpect(jsonPath("$.actions").doesNotExist());
        mvc.perform(get("/api/chatbot/conversation").session(session))
            .andExpect(jsonPath("$.messages.length()").value(2))
            .andExpect(jsonPath("$.messages[0].role").value("user"));
        mvc.perform(delete("/api/chatbot/conversation").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/chatbot/conversation").session(session))
            .andExpect(jsonPath("$.messages.length()").value(0));
        assertFalse(session.isInvalid());
        assertEquals("preserve", session.getAttribute("other.app"));
    }

    @Test void hostileOriginsAndCrossSiteFetchAreDeniedBeforeGateway() throws Exception {
        for (String origin : List.of("null", "https://evil.example", "http://localhost:8082", "http://localhost/", "http://localhost?x=1", "http://user@localhost")) {
            mvc.perform(post("/api/chatbot/chat").header("Origin", origin).contentType("application/json").content(body()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_DENIED"));
        }
        mvc.perform(get("/api/chatbot/config").header("Sec-Fetch-Site", "cross-site"))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/chatbot/conversation").header("Sec-Fetch-Site", "cross-site"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/chatbot/config").header("Origin", "http://localhost")).andExpect(status().isOk());
        assertEquals(0, gateway.calls);
    }

    @Test void validatesUuidMessageAndInputKind() throws Exception {
        for (String body : List.of("{}", "not-json", "{\"requestId\":\"bad\",\"message\":\"hi\",\"inputKind\":\"TEXT\"}")) {
            mvc.perform(post("/api/chatbot/chat").contentType("application/json").content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        String invalid = json.writeValueAsString(new ChatbotDtos.Request(UUID.randomUUID().toString(), "안녕", "AUDIO"));
        mvc.perform(post("/api/chatbot/chat").contentType("application/json").content(invalid))
            .andExpect(status().isBadRequest());
        assertEquals(0, gateway.calls);
    }

    @Test void rateLimitSurvivesConversationResetAndIsSessionIsolated() throws Exception {
        MockHttpSession session = new MockHttpSession();
        for (int i = 0; i < 12; i++) mvc.perform(post("/api/chatbot/chat").session(session)
            .contentType("application/json").content(body())).andExpect(status().isOk());
        mvc.perform(delete("/api/chatbot/conversation").session(session)).andExpect(status().isNoContent());
        mvc.perform(post("/api/chatbot/chat").session(session).contentType("application/json").content(body()))
            .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        mvc.perform(post("/api/chatbot/chat").session(new MockHttpSession()).contentType("application/json").content(body()))
            .andExpect(status().isOk());
    }

    @Test void gatewayFailureHasStableErrorAndNoCommittedConversation() throws Exception {
        gateway.failure = new Problem(502, "GEMINI_UNAVAILABLE", "AI 응답을 받지 못했습니다.", true);
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/api/chatbot/chat").session(session).contentType("application/json").content(body()))
            .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("GEMINI_UNAVAILABLE"))
            .andExpect(jsonPath("$.retryable").value(true));
        mvc.perform(get("/api/chatbot/conversation").session(session)).andExpect(jsonPath("$.messages.length()").value(0));
    }

    private String body() throws Exception {
        return json.writeValueAsString(new ChatbotDtos.Request(UUID.randomUUID().toString(), "안녕", "TEXT"));
    }
    private static final class StubGateway implements ChatbotGateway {
        int calls;
        Problem failure;
        public ChatbotDtos.Answer generate(ChatbotDtos.Context context) {
            calls++;
            if (failure != null) throw failure;
            return new ChatbotDtos.Answer("가상 응답", List.of());
        }
        public String provider() { return "gemini"; }
        public String model() { return "test-stub"; }
        public boolean configured() { return true; }
        public boolean liveVerified() { return false; }
        public String lastVerifiedAt() { return null; }
    }
}
