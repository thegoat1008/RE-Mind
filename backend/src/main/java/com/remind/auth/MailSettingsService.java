package com.remind.auth;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * The sending mail account. Saved from the local settings page into auth_mail_settings and applied at once;
 * AUTH_MAIL_* values (.env.community) are the fallback. With neither, codes are printed in the server terminal.
 */
public class MailSettingsService implements VerificationMailer {
    /** Checks that the SMTP server accepts the login before settings are saved. */
    @FunctionalInterface
    public interface SmtpProbe { void check(JavaMailSenderImpl sender) throws MessagingException; }

    public record Settings(String host, int port, String username, String password, String from) { }
    public record Update(String username, String password, String from) { }
    public record Status(boolean configured, String source, String username, String from, String host, int port, String updatedAt) { }

    private static final Logger log = LoggerFactory.getLogger(MailSettingsService.class);
    private static final String GMAIL_HOST = "smtp.gmail.com";
    private static final int GMAIL_PORT = 587;
    private record Active(JavaMailSenderImpl sender, String from, String source, Settings settings, Instant updatedAt) { }

    private final JdbcClient jdbc;
    private final Settings fallback;
    private final SmtpProbe probe;
    private final Clock clock;
    private volatile Active active;

    public MailSettingsService(JdbcClient jdbc, Settings fallback, SmtpProbe probe, Clock clock) {
        this.jdbc = jdbc;
        this.fallback = fallback;
        this.probe = probe;
        this.clock = clock;
    }

    public void initialize() {
        jdbc.sql("""
            CREATE TABLE IF NOT EXISTS auth_mail_settings (
              id INT NOT NULL PRIMARY KEY,
              host VARCHAR(200) NOT NULL,
              port INT NOT NULL,
              username VARCHAR(254) NOT NULL,
              password VARCHAR(200) NOT NULL,
              from_address VARCHAR(254) NOT NULL,
              updated_at DATETIME(6) NOT NULL
            )""").update();
        reload();
    }

    @Override public void sendSignupCode(String email, String name, String code) {
        Active current = active;
        if (current == null) {
            log.warn("메일 설정이 없어 인증 코드를 터미널에 표시합니다. {} 의 인증 코드: {}", email, code);
            return;
        }
        send(current, email, VerificationMailer.subject(), VerificationMailer.body(name, code, AuthService.CODE_TTL.toMinutes()));
    }

    public Status status() {
        Active current = active;
        if (current == null) return new Status(false, "none", null, null, null, 0, null);
        return new Status(true, current.source(), current.settings().username(), current.from(),
            current.settings().host(), current.settings().port(),
            current.updatedAt() == null ? null : current.updatedAt().toString());
    }

    /** Logs in to the SMTP server with the new account; saves and applies it only when that works. */
    public Status save(Update update) {
        if (update == null) throw invalid("입력 내용을 확인해 주세요.");
        String username = AuthService.email(update.username());
        String password = update.password() == null ? "" : update.password().replace(" ", "").strip();
        if (password.isEmpty()) throw invalid("앱 비밀번호를 입력해 주세요.");
        if (password.length() > 200) throw invalid("앱 비밀번호가 너무 길어요.");
        String from = update.from() == null || update.from().isBlank() ? username : AuthService.email(update.from());
        Settings settings = new Settings(GMAIL_HOST, GMAIL_PORT, username, password, from);
        JavaMailSenderImpl sender = sender(settings);
        try {
            probe.check(sender);
        } catch (AuthenticationFailedException e) {
            throw new AuthException(400, "MAIL_LOGIN_FAILED",
                "Gmail 주소나 앱 비밀번호가 맞지 않아요. 일반 비밀번호가 아니라 16자리 앱 비밀번호를 넣어 주세요.");
        } catch (MessagingException e) {
            log.warn("SMTP connection check failed for {}", username, e);
            throw new AuthException(503, "MAIL_CONNECT_FAILED", "Gmail 서버에 연결하지 못했어요. 인터넷 연결을 확인해 주세요.");
        }
        Instant now = clock.instant();
        jdbc.sql("DELETE FROM auth_mail_settings WHERE id = 1").update();
        jdbc.sql("""
            INSERT INTO auth_mail_settings (id, host, port, username, password, from_address, updated_at)
            VALUES (1, :host, :port, :username, :password, :from, :now)""")
            .param("host", settings.host()).param("port", settings.port()).param("username", username)
            .param("password", password).param("from", from)
            .param("now", LocalDateTime.ofInstant(now, ZoneOffset.UTC)).update();
        active = new Active(sender, from, "web", settings, now);
        log.info("Signup mail account changed to {}", username);
        return status();
    }

    /** Removes the saved account; falls back to AUTH_MAIL_* or terminal output. */
    public Status clear() {
        jdbc.sql("DELETE FROM auth_mail_settings WHERE id = 1").update();
        reload();
        return status();
    }

    public void sendTest(String to) {
        String address = AuthService.email(to);
        Active current = active;
        if (current == null) throw new AuthException(409, "MAIL_NOT_CONFIGURED", "먼저 보내는 Gmail 계정을 저장해 주세요.");
        send(current, address, "[RE-Mind] 메일 설정 확인",
            "RE-Mind 인증 메일 설정이 잘 되었어요.\n이 메일이 보이면 회원가입 인증 코드도 이 계정으로 발송됩니다.");
    }

    private void send(Active current, String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(current.from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            current.sender().send(message);
        } catch (MailAuthenticationException e) {
            throw new AuthException(503, "MAIL_LOGIN_FAILED", "Gmail 로그인에 실패했어요. 관리 화면에서 앱 비밀번호를 다시 저장해 주세요.");
        } catch (MailException e) {
            log.warn("Mail to {} failed", to, e);
            throw new AuthException(503, "MAIL_FAILED", "메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
    }

    private void reload() {
        Optional<Active> saved = jdbc.sql("SELECT * FROM auth_mail_settings WHERE id = 1")
            .query((rs, n) -> {
                Settings s = new Settings(rs.getString("host"), rs.getInt("port"), rs.getString("username"),
                    rs.getString("password"), rs.getString("from_address"));
                LocalDateTime at = rs.getObject("updated_at", LocalDateTime.class);
                return new Active(sender(s), s.from(), "web", s, at == null ? null : at.toInstant(ZoneOffset.UTC));
            }).optional();
        if (saved.isPresent()) { active = saved.get(); return; }
        if (fallback != null && !blank(fallback.username()) && !blank(fallback.password())) {
            String from = blank(fallback.from()) ? fallback.username().strip() : fallback.from().strip();
            Settings s = new Settings(blank(fallback.host()) ? GMAIL_HOST : fallback.host().strip(), fallback.port(),
                fallback.username().strip(), fallback.password().replace(" ", ""), from);
            active = new Active(sender(s), from, "env", s, null);
            return;
        }
        active = null;
    }

    private static JavaMailSenderImpl sender(Settings s) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(s.host());
        sender.setPort(s.port());
        sender.setUsername(s.username());
        sender.setPassword(s.password());
        sender.setDefaultEncoding("UTF-8");
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static AuthException invalid(String message) { return new AuthException(400, "INVALID_INPUT", message); }
}
