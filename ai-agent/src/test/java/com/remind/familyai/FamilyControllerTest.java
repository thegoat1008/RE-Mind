package com.remind.familyai;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class FamilyControllerTest {
    private MockMvc mvc;
    private final JsonMapper json = JsonMapper.builder().build();
    @BeforeEach void setup() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-24T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        FamilyService service = new FamilyService(new DemoPlanner(), new KnowledgeBase(json), clock);
        mvc = MockMvcBuilders.standaloneSetup(new FamilyController(service, clock)).setControllerAdvice(new ProblemAdvice()).build();
    }
    @Test void stateHasStableMemberIdsAndSeoulDate() throws Exception {
        mvc.perform(get("/api/family-ai/state")).andExpect(status().isOk())
            .andExpect(jsonPath("$.today").value("2026-10-24"))
            .andExpect(jsonPath("$.actorId").value("demo-me"))
            .andExpect(jsonPath("$.members[1].id").value("demo-mom"));
    }
    @Test void rejectsCrossSiteOriginBeforeModelInvocation() throws Exception {
        mvc.perform(post("/api/family-ai/chat").header("Origin", "https://evil.example").contentType("application/json").content(body()))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_DENIED"));
        mvc.perform(delete("/api/family-ai/session").header("Sec-Fetch-Site", "cross-site"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/family-ai/state").header("Origin", "null"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/family-ai/state").header("Origin", "http://localhost"))
            .andExpect(status().isOk());
    }
    @Test void boundedRateLimitRejectsThirteenthChatWithinMinute() throws Exception {
        MockHttpSession session = new MockHttpSession();
        for (int i = 0; i < 12; i++) mvc.perform(post("/api/family-ai/chat").session(session).contentType("application/json").content(body())).andExpect(status().isOk());
        mvc.perform(post("/api/family-ai/chat").session(session).contentType("application/json").content(body()))
            .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }
    @Test void validatesBodyAndResetInvalidatesOnlyCurrentSession() throws Exception {
        mvc.perform(post("/api/family-ai/chat").contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/api/family-ai/state").session(session)).andExpect(status().isOk());
        mvc.perform(delete("/api/family-ai/session").session(session)).andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertTrue(session.isInvalid());
    }
    private String body() throws Exception {
        return json.writeValueAsString(new Models.ChatRequest(UUID.randomUUID().toString(), "2026-10-24 기록: 산책했어요", "2026-10-24", "TEXT"));
    }
}
