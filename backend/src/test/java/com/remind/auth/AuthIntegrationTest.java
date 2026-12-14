package com.remind.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("community-test")
class AuthIntegrationTest {
    @TestConfiguration
    static class Mail {
        @Bean @Primary Inbox inbox() { return new Inbox(); }
    }
    static class Inbox implements VerificationMailer {
        final Map<String, String> codes = new ConcurrentHashMap<>();
        @Override public void sendSignupCode(String email, String name, String code) { codes.put(email, code); }
    }

    @Value("${local.server.port}") int port;
    @Autowired Inbox inbox;

    record Reply(int status, String body) { }

    Reply call(String method, String path, String token, Object body) {
        var request = RestClient.create("http://127.0.0.1:" + port).method(HttpMethod.valueOf(method))
            .uri("/api/auth" + path).contentType(MediaType.APPLICATION_JSON);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.body(body);
        return request.exchange((req, response) -> new Reply(response.getStatusCode().value(),
            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));
    }

    static String field(Reply reply, String key) {
        var matcher = java.util.regex.Pattern.compile("\"" + key + "\":\"([^\"]*)\"").matcher(reply.body());
        assertTrue(matcher.find(), reply.body());
        return matcher.group(1);
    }

    @Test void fullSignupLoginLogoutFlowOverHttp() {
        String email = "flow-" + UUID.randomUUID() + "@example.com";
        Reply started = call("POST", "/signup", null, Map.of("name", "김지은", "email", email, "password", "password123", "privacyAgreed", true));
        assertEquals(202, started.status(), started.body());
        assertTrue(started.body().contains("\"resendAfterSeconds\":60"), started.body());

        Reply verified = call("POST", "/signup/verify", null, Map.of("email", email, "code", inbox.codes.get(email)));
        assertEquals(201, verified.status(), verified.body());
        String token = field(verified, "token");
        assertEquals("김지은", field(verified, "name"));

        Reply me = call("GET", "/me", token, null);
        assertEquals(200, me.status(), me.body());
        assertEquals(email, field(me, "email"));
        assertFalse(me.body().contains("password"), me.body());

        Reply login = call("POST", "/login", null, Map.of("email", email, "password", "password123"));
        assertEquals(200, login.status(), login.body());

        assertEquals(204, call("POST", "/logout", token, null).status());
        assertEquals(401, call("GET", "/me", token, null).status());
    }

    @Test void errorsCarryStableCodesAndKoreanMessages() {
        String email = "err-" + UUID.randomUUID() + "@example.com";
        Reply invalid = call("POST", "/signup", null, Map.of("name", "지은", "email", "bad", "password", "password123", "privacyAgreed", true));
        assertEquals(400, invalid.status());
        assertEquals("INVALID_INPUT", field(invalid, "code"));
        assertEquals("이메일 형식을 확인해 주세요.", field(invalid, "message"));

        assertEquals(202, call("POST", "/signup", null, Map.of("name", "지은", "email", email, "password", "password123", "privacyAgreed", true)).status());
        Reply tooSoon = call("POST", "/signup/resend", null, Map.of("email", email));
        assertEquals(429, tooSoon.status());
        assertEquals("RESEND_TOO_SOON", field(tooSoon, "code"));

        Reply wrongLogin = call("POST", "/login", null, Map.of("email", email, "password", "password123"));
        assertEquals(401, wrongLogin.status());
        assertEquals("LOGIN_FAILED", field(wrongLogin, "code"));

        assertEquals(400, call("POST", "/login", null, "{not json").status());
        assertEquals(401, call("GET", "/me", null, null).status());
    }

    @Test void mailSettingsApiAnswersThisPcWithoutRevealingPassword() {
        Reply status = call("GET", "/admin/mail", null, null);
        assertEquals(200, status.status(), status.body());
        assertTrue(status.body().contains("\"configured\":"), status.body());
        assertFalse(status.body().contains("password"), status.body());
        Reply invalid = call("PUT", "/admin/mail", null, Map.of("username", "bad", "password", "x"));
        assertEquals(400, invalid.status());
        assertEquals("INVALID_INPUT", field(invalid, "code"));
    }
}
