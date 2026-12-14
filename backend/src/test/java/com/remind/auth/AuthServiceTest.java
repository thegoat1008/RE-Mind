package com.remind.auth;

import static com.remind.auth.AuthDtos.*;
import static org.assertj.core.api.Assertions.*;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class AuthServiceTest {
    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-14T00:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
    record Mail(String email, String name, String code) { }
    static final class CapturingMailer implements VerificationMailer {
        final List<Mail> sent = new ArrayList<>();
        boolean fail;
        @Override public void sendSignupCode(String email, String name, String code) {
            if (fail) throw new IllegalStateException("smtp down");
            sent.add(new Mail(email, name, code));
        }
        String lastCode() { return sent.get(sent.size() - 1).code(); }
    }

    MutableClock clock;
    CapturingMailer mailer;
    AuthService service;
    JdbcClient jdbc;

    @BeforeEach void setUp() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:auth-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = JdbcClient.create(dataSource);
        clock = new MutableClock();
        mailer = new CapturingMailer();
        service = new AuthService(jdbc, mailer, clock, new SecureRandom());
        service.initializeSchema();
        service.initializeSchema(); // idempotent on restart
    }

    SignupRequest signup(String email) { return new SignupRequest("김지은", email, "password123", true); }

    AuthResult register(String email) {
        service.startSignup(signup(email));
        return service.verifySignup(new VerifyRequest(email, mailer.lastCode()));
    }

    @Test void signupMailsCodeToTypedAddressAndVerifiedAccountCanLogIn() {
        SignupStarted started = service.startSignup(new SignupRequest(" 김지은 ", "  Jieun@Example.COM ", "password123", true));
        assertThat(started.email()).isEqualTo("jieun@example.com");
        assertThat(started.codeExpiresInSeconds()).isEqualTo(600);
        assertThat(started.resendAfterSeconds()).isEqualTo(60);
        assertThat(mailer.sent).singleElement().satisfies(mail -> {
            assertThat(mail.email()).isEqualTo("jieun@example.com");
            assertThat(mail.name()).isEqualTo("김지은");
            assertThat(mail.code()).matches("\\d{4}");
        });
        // No account until the code is confirmed.
        assertThatThrownBy(() -> service.login(new LoginRequest("jieun@example.com", "password123")))
            .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("LOGIN_FAILED"));

        AuthResult verified = service.verifySignup(new VerifyRequest("JIEUN@example.com", mailer.lastCode()));
        assertThat(verified.token()).matches("[0-9a-f]{64}");
        assertThat(verified.user().name()).isEqualTo("김지은");
        assertThat(service.me("Bearer " + verified.token())).isEqualTo(verified.user());

        AuthResult login = service.login(new LoginRequest(" JIEUN@example.com ", "password123"));
        assertThat(login.user()).isEqualTo(verified.user());
        assertThat(login.token()).isNotEqualTo(verified.token());
    }

    @Test void passwordIsStoredHashedNotInPlainText() {
        register("hash@example.com");
        String stored = jdbc.sql("SELECT password_hash FROM auth_accounts").query(String.class).single();
        assertThat(stored).startsWith("pbkdf2$").doesNotContain("password123");
        String codeHashes = jdbc.sql("SELECT COUNT(*) FROM auth_pending_signups").query(String.class).single();
        assertThat(codeHashes).isEqualTo("0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-an-email", "a@b", "a b@example.com", "a@-example.com"})
    void rejectsInvalidEmail(String email) {
        assertCode(() -> service.startSignup(signup(email)), "INVALID_INPUT");
        assertThat(mailer.sent).isEmpty();
    }

    @Test void rejectsShortPasswordBlankNameAndMissingConsent() {
        assertCode(() -> service.startSignup(new SignupRequest("지은", "a@example.com", "short7!", true)), "INVALID_INPUT");
        assertCode(() -> service.startSignup(new SignupRequest("  ", "a@example.com", "password123", true)), "INVALID_INPUT");
        assertCode(() -> service.startSignup(new SignupRequest("지은", "a@example.com", "password123", false)), "PRIVACY_REQUIRED");
        assertCode(() -> service.startSignup(new SignupRequest("지은", "a@example.com", "password123", null)), "PRIVACY_REQUIRED");
        assertThat(mailer.sent).isEmpty();
    }

    @Test void registeredEmailCannotSignUpAgain() {
        register("taken@example.com");
        assertCode(() -> service.startSignup(signup("TAKEN@example.com")), "EMAIL_TAKEN");
    }

    @Test void wrongCodeCountsAttemptsAndLocksAfterFive() {
        service.startSignup(signup("wrong@example.com"));
        String right = mailer.lastCode();
        String wrong = right.equals("0000") ? "1111" : "0000";
        for (int i = 0; i < 5; i++) assertCode(() -> service.verifySignup(new VerifyRequest("wrong@example.com", wrong)), "CODE_MISMATCH");
        assertCode(() -> service.verifySignup(new VerifyRequest("wrong@example.com", right)), "TOO_MANY_ATTEMPTS");
        clock.advance(Duration.ofSeconds(60));
        service.resendCode(new EmailRequest("wrong@example.com"));
        assertThat(service.verifySignup(new VerifyRequest("wrong@example.com", mailer.lastCode())).token()).isNotBlank();
    }

    @Test void codeExpiresAfterTenMinutes() {
        service.startSignup(signup("late@example.com"));
        clock.advance(Duration.ofMinutes(10));
        assertCode(() -> service.verifySignup(new VerifyRequest("late@example.com", mailer.lastCode())), "CODE_EXPIRED");
    }

    @Test void codeMustBeFourDigits() {
        service.startSignup(signup("digits@example.com"));
        assertCode(() -> service.verifySignup(new VerifyRequest("digits@example.com", "12a4")), "INVALID_INPUT");
        assertCode(() -> service.verifySignup(new VerifyRequest("digits@example.com", "12345")), "INVALID_INPUT");
        assertCode(() -> service.verifySignup(new VerifyRequest("nobody@example.com", "1234")), "SIGNUP_NOT_FOUND");
    }

    @Test void resendWaitsSixtySecondsReplacesOldCodeAndIsCappedPerHour() {
        service.startSignup(signup("resend@example.com"));
        String first = mailer.lastCode();
        AuthException tooSoon = catchThrowableOfType(AuthException.class, () -> service.resendCode(new EmailRequest("resend@example.com")));
        assertThat(tooSoon.code()).isEqualTo("RESEND_TOO_SOON");
        assertThat(tooSoon.retryAfterSeconds()).isEqualTo(60);
        assertCode(() -> service.startSignup(signup("resend@example.com")), "RESEND_TOO_SOON");

        for (int i = 0; i < 4; i++) { clock.advance(Duration.ofSeconds(60)); service.resendCode(new EmailRequest("resend@example.com")); }
        assertThat(mailer.sent).hasSize(5);
        clock.advance(Duration.ofSeconds(60));
        assertCode(() -> service.resendCode(new EmailRequest("resend@example.com")), "TOO_MANY_CODES");
        clock.advance(Duration.ofHours(1));
        service.resendCode(new EmailRequest("resend@example.com"));
        assertThat(mailer.sent).hasSize(6);

        String latest = mailer.lastCode();
        if (!first.equals(latest)) assertCode(() -> service.verifySignup(new VerifyRequest("resend@example.com", first)), "CODE_MISMATCH");
        assertThat(service.verifySignup(new VerifyRequest("resend@example.com", latest)).user().email()).isEqualTo("resend@example.com");
    }

    @Test void mailFailureReportsAndAllowsImmediateRetry() {
        mailer.fail = true;
        assertCode(() -> service.startSignup(signup("smtp@example.com")), "MAIL_FAILED");
        mailer.fail = false;
        service.resendCode(new EmailRequest("smtp@example.com"));
        assertThat(mailer.sent).hasSize(1);
    }

    @Test void wrongPasswordLocksAccountForFiveMinutesAfterFiveFailures() {
        register("lock@example.com");
        assertCode(() -> service.login(new LoginRequest("nobody@example.com", "password123")), "LOGIN_FAILED");
        for (int i = 0; i < 5; i++) assertCode(() -> service.login(new LoginRequest("lock@example.com", "wrong-pass")), "LOGIN_FAILED");
        assertCode(() -> service.login(new LoginRequest("lock@example.com", "password123")), "ACCOUNT_LOCKED");
        clock.advance(Duration.ofMinutes(5));
        assertThat(service.login(new LoginRequest("lock@example.com", "password123")).token()).isNotBlank();
    }

    @Test void sessionsExpireAndLogoutRevokes() {
        AuthResult result = register("session@example.com");
        String bearer = "Bearer " + result.token();
        service.logout(bearer);
        assertCode(() -> service.me(bearer), "UNAUTHORIZED");

        String again = "Bearer " + service.login(new LoginRequest("session@example.com", "password123")).token();
        clock.advance(Duration.ofDays(30));
        assertCode(() -> service.me(again), "UNAUTHORIZED");
        assertCode(() -> service.me(null), "UNAUTHORIZED");
        assertCode(() -> service.me("Bearer not-a-token"), "UNAUTHORIZED");
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo(code));
    }
}
