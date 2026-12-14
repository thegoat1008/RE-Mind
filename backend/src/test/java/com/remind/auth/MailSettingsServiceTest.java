package com.remind.auth;

import static org.assertj.core.api.Assertions.*;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.web.MockHttpServletRequest;

class MailSettingsServiceTest {
    JdbcClient jdbc;
    final List<JavaMailSenderImpl> probed = new ArrayList<>();
    MessagingException probeFailure;
    final MailSettingsService.SmtpProbe probe = sender -> { probed.add(sender); if (probeFailure != null) throw probeFailure; };
    static final MailSettingsService.Settings NO_ENV = new MailSettingsService.Settings("smtp.gmail.com", 587, "", "", "");

    @BeforeEach void setUp() {
        jdbc = JdbcClient.create(new DriverManagerDataSource("jdbc:h2:mem:mail-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
    }

    MailSettingsService service(MailSettingsService.Settings env) {
        MailSettingsService service = new MailSettingsService(jdbc, env, probe, Clock.systemUTC());
        service.initialize();
        return service;
    }

    @Test void withoutAnyAccountCodesGoToTerminalAndTestMailIsRefused() {
        MailSettingsService mail = service(NO_ENV);
        assertThat(mail.status().configured()).isFalse();
        assertThatCode(() -> mail.sendSignupCode("a@example.com", "지은", "1234")).doesNotThrowAnyException();
        assertCode(() -> mail.sendTest("a@example.com"), "MAIL_NOT_CONFIGURED");
    }

    @Test void savedAccountIsCheckedAppliedAtOnceAndKeptAfterRestart() {
        MailSettingsService mail = service(NO_ENV);
        MailSettingsService.Status saved = mail.save(new MailSettingsService.Update(" Sender@Gmail.com ", "abcd efgh ijkl mnop", ""));
        assertThat(probed).singleElement().satisfies(sender -> {
            assertThat(sender.getHost()).isEqualTo("smtp.gmail.com");
            assertThat(sender.getPort()).isEqualTo(587);
            assertThat(sender.getUsername()).isEqualTo("sender@gmail.com");
            assertThat(sender.getPassword()).isEqualTo("abcdefghijklmnop");
        });
        assertThat(saved.configured()).isTrue();
        assertThat(saved.source()).isEqualTo("web");
        assertThat(saved.username()).isEqualTo("sender@gmail.com");
        assertThat(saved.from()).isEqualTo("sender@gmail.com");
        assertThat(saved.toString()).doesNotContain("abcdefghijklmnop");

        MailSettingsService restarted = service(NO_ENV);
        assertThat(restarted.status().username()).isEqualTo("sender@gmail.com");
        assertThat(restarted.status().source()).isEqualTo("web");
    }

    @Test void wrongAppPasswordIsRejectedAndNothingIsSaved() {
        MailSettingsService mail = service(NO_ENV);
        probeFailure = new AuthenticationFailedException("535 bad credentials");
        assertCode(() -> mail.save(new MailSettingsService.Update("sender@gmail.com", "wrong", "")), "MAIL_LOGIN_FAILED");
        probeFailure = new MessagingException("no route");
        assertCode(() -> mail.save(new MailSettingsService.Update("sender@gmail.com", "wrong", "")), "MAIL_CONNECT_FAILED");
        assertThat(mail.status().configured()).isFalse();
        assertThat(jdbc.sql("SELECT COUNT(*) FROM auth_mail_settings").query(Long.class).single()).isZero();
    }

    @Test void invalidInputIsRejectedBeforeContactingGmail() {
        MailSettingsService mail = service(NO_ENV);
        assertCode(() -> mail.save(new MailSettingsService.Update("not-an-email", "abcdefghijklmnop", "")), "INVALID_INPUT");
        assertCode(() -> mail.save(new MailSettingsService.Update("sender@gmail.com", "   ", "")), "INVALID_INPUT");
        assertCode(() -> mail.save(null), "INVALID_INPUT");
        assertThat(probed).isEmpty();
    }

    @Test void envAccountIsFallbackAndClearingWebAccountReturnsToIt() {
        MailSettingsService mail = service(new MailSettingsService.Settings("smtp.gmail.com", 587, "env@gmail.com", "envpassword", ""));
        assertThat(mail.status().source()).isEqualTo("env");
        assertThat(mail.status().username()).isEqualTo("env@gmail.com");
        mail.save(new MailSettingsService.Update("web@gmail.com", "webpassword", "team@gmail.com"));
        assertThat(mail.status().source()).isEqualTo("web");
        assertThat(mail.status().from()).isEqualTo("team@gmail.com");
        assertThat(mail.clear().source()).isEqualTo("env");
        assertThat(service(NO_ENV).status().configured()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
        "127.0.0.1, 127.0.0.1, -, -, true",
        "127.0.0.1, localhost, http://localhost:5180, -, true",
        "0:0:0:0:0:0:0:1, localhost, http://127.0.0.1:5180, -, true",
        "127.0.0.1, 172.20.0.10, http://172.20.0.10:5180, -, false",
        "127.0.0.1, 192.168.0.5, -, -, false",
        "127.0.0.1, localhost, http://192.168.0.5:5180, -, false",
        "192.168.0.5, localhost, -, -, false",
        "127.0.0.1, localhost, -, 192.168.0.5, false",
        "127.0.0.1, 127.0.0.1, -, 127.0.0.1, true",
        "127.0.0.1, 127.0.0.1, -, ::ffff:127.0.0.1, true",
        "127.0.0.1, 127.0.0.1, -, '127.0.0.1, 172.30.0.5', false",
        "127.0.0.1, 127.0.0.1, -, '10.0.0.9, 127.0.0.1', true",
        "127.0.0.1, 127.0.0.1, -, not-an-ip, false",
        "127.0.0.1, localhost, ://bad, -, false"})
    void settingsApiOnlyAnswersScreensOpenedOnThisPc(String remote, String host, String origin, String forwarded, boolean allowed) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remote);
        request.setServerName(host);
        if (origin != null) request.addHeader("Origin", origin);
        if (forwarded != null) request.addHeader("X-Forwarded-For", forwarded);
        if (allowed) assertThatCode(() -> AuthMailController.requireLocal(request)).doesNotThrowAnyException();
        else assertCode(() -> AuthMailController.requireLocal(request), "LOCAL_ONLY");
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo(code));
    }
}
