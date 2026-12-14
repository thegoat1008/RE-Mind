package com.remind.auth;

import static com.remind.auth.AuthDtos.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Email signup with a mailed 4-digit code, password login and bearer sessions.
 * Uses its own auth_* tables (created if missing) so it never touches the community schema.
 * Times are stored as UTC DATETIME values.
 */
public class AuthService {
    static final Duration CODE_TTL = Duration.ofMinutes(10);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    static final Duration SEND_WINDOW = Duration.ofHours(1);
    static final Duration SESSION_TTL = Duration.ofDays(30);
    static final Duration LOGIN_LOCK = Duration.ofMinutes(5);
    static final int MAX_CODE_ATTEMPTS = 5;
    static final int MAX_SENDS_PER_WINDOW = 5;
    static final int MAX_LOGIN_FAILURES = 5;
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+");
    private static final Pattern TOKEN = Pattern.compile("Bearer [0-9a-f]{64}");
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final JdbcClient jdbc;
    private final VerificationMailer mailer;
    private final Clock clock;
    private final SecureRandom random;
    private final PasswordHasher passwords;
    /** Compared against when the e-mail is unknown, so a failed login costs the same time either way. */
    private final String dummyHash;

    public AuthService(JdbcClient jdbc, VerificationMailer mailer, Clock clock, SecureRandom random) {
        this.jdbc = jdbc;
        this.mailer = mailer;
        this.clock = clock;
        this.random = random;
        this.passwords = new PasswordHasher(random);
        this.dummyHash = passwords.hash("remind-dummy-password");
    }

    public void initializeSchema() {
        jdbc.sql("""
            CREATE TABLE IF NOT EXISTS auth_accounts (
              id BIGINT AUTO_INCREMENT PRIMARY KEY,
              email VARCHAR(254) NOT NULL,
              name VARCHAR(30) NOT NULL,
              password_hash VARCHAR(200) NOT NULL,
              privacy_agreed_at DATETIME(6) NOT NULL,
              created_at DATETIME(6) NOT NULL,
              failed_logins INT NOT NULL DEFAULT 0,
              locked_until DATETIME(6) NULL,
              CONSTRAINT uk_auth_accounts_email UNIQUE (email)
            )""").update();
        jdbc.sql("""
            CREATE TABLE IF NOT EXISTS auth_pending_signups (
              email VARCHAR(254) NOT NULL PRIMARY KEY,
              name VARCHAR(30) NOT NULL,
              password_hash VARCHAR(200) NOT NULL,
              code_hash CHAR(64) NOT NULL,
              code_expires_at DATETIME(6) NOT NULL,
              attempts INT NOT NULL,
              last_sent_at DATETIME(6) NOT NULL,
              send_window_started_at DATETIME(6) NOT NULL,
              send_count INT NOT NULL,
              privacy_agreed_at DATETIME(6) NOT NULL
            )""").update();
        jdbc.sql("""
            CREATE TABLE IF NOT EXISTS auth_sessions (
              token_hash CHAR(64) NOT NULL PRIMARY KEY,
              account_id BIGINT NOT NULL,
              created_at DATETIME(6) NOT NULL,
              expires_at DATETIME(6) NOT NULL,
              CONSTRAINT fk_auth_sessions_account FOREIGN KEY (account_id) REFERENCES auth_accounts (id) ON DELETE CASCADE
            )""").update();
    }

    // ---------- signup ----------

    public SignupStarted startSignup(SignupRequest request) {
        if (request == null) throw invalid("입력 내용을 확인해 주세요.");
        String email = email(request.email());
        String name = name(request.name());
        String password = password(request.password());
        if (!Boolean.TRUE.equals(request.privacyAgreed()))
            throw new AuthException(400, "PRIVACY_REQUIRED", "개인정보 수집·이용에 동의해 주세요.");
        if (accountExists(email)) throw emailTaken();
        Instant now = clock.instant();
        Optional<Pending> pending = pending(email);
        int sends = pending.map(p -> sendsAllowed(p, now)).orElse(0);
        Instant windowStart = pending.filter(p -> sends > 0).map(Pending::windowStart).orElse(now);
        String code = newCode();
        jdbc.sql("DELETE FROM auth_pending_signups WHERE email = :email").param("email", email).update();
        jdbc.sql("""
            INSERT INTO auth_pending_signups (email, name, password_hash, code_hash, code_expires_at, attempts,
              last_sent_at, send_window_started_at, send_count, privacy_agreed_at)
            VALUES (:email, :name, :hash, :code, :expires, 0, :now, :window, :sends, :now)""")
            .param("email", email).param("name", name).param("hash", passwords.hash(password))
            .param("code", codeHash(email, code)).param("expires", utc(now.plus(CODE_TTL)))
            .param("now", utc(now)).param("window", utc(windowStart)).param("sends", sends + 1).update();
        deliver(email, name, code, now);
        return started(email);
    }

    public SignupStarted resendCode(EmailRequest request) {
        String email = email(request == null ? null : request.email());
        if (accountExists(email)) throw emailTaken();
        Pending pending = pending(email).orElseThrow(AuthService::signupNotFound);
        Instant now = clock.instant();
        int sends = sendsAllowed(pending, now);
        Instant windowStart = sends > 0 ? pending.windowStart() : now;
        String code = newCode();
        jdbc.sql("""
            UPDATE auth_pending_signups SET code_hash = :code, code_expires_at = :expires, attempts = 0,
              last_sent_at = :now, send_window_started_at = :window, send_count = :sends WHERE email = :email""")
            .param("code", codeHash(email, code)).param("expires", utc(now.plus(CODE_TTL))).param("now", utc(now))
            .param("window", utc(windowStart)).param("sends", sends + 1).param("email", email).update();
        deliver(email, pending.name(), code, now);
        return started(email);
    }

    public AuthResult verifySignup(VerifyRequest request) {
        String email = email(request == null ? null : request.email());
        String code = request.code() == null ? "" : request.code().strip();
        if (!code.matches("\\d{4}")) throw invalid("인증 코드 숫자 4자리를 입력해 주세요.");
        if (accountExists(email)) throw emailTaken();
        Pending pending = pending(email).orElseThrow(AuthService::signupNotFound);
        Instant now = clock.instant();
        if (pending.attempts() >= MAX_CODE_ATTEMPTS)
            throw new AuthException(429, "TOO_MANY_ATTEMPTS", "인증 코드를 여러 번 틀렸어요. 코드를 다시 받아 주세요.");
        if (!now.isBefore(pending.codeExpiresAt()))
            throw new AuthException(410, "CODE_EXPIRED", "인증 코드가 만료됐어요. 코드를 다시 받아 주세요.");
        if (!MessageDigest.isEqual(bytes(pending.codeHash()), bytes(codeHash(email, code)))) {
            jdbc.sql("UPDATE auth_pending_signups SET attempts = attempts + 1 WHERE email = :email").param("email", email).update();
            int left = MAX_CODE_ATTEMPTS - pending.attempts() - 1;
            throw new AuthException(400, "CODE_MISMATCH", left > 0
                ? "인증 코드가 맞지 않아요. " + left + "번 더 시도할 수 있어요."
                : "인증 코드를 여러 번 틀렸어요. 코드를 다시 받아 주세요.");
        }
        long id;
        try {
            jdbc.sql("""
                INSERT INTO auth_accounts (email, name, password_hash, privacy_agreed_at, created_at, failed_logins)
                VALUES (:email, :name, :hash, :agreed, :now, 0)""")
                .param("email", email).param("name", pending.name()).param("hash", pending.passwordHash())
                .param("agreed", utc(pending.privacyAgreedAt())).param("now", utc(now)).update();
        } catch (DuplicateKeyException e) {
            throw emailTaken();
        }
        id = jdbc.sql("SELECT id FROM auth_accounts WHERE email = :email").param("email", email).query(Long.class).single();
        jdbc.sql("DELETE FROM auth_pending_signups WHERE email = :email").param("email", email).update();
        return new AuthResult(newSession(id, now), new User(id, pending.name(), email));
    }

    // ---------- login & session ----------

    public AuthResult login(LoginRequest request) {
        String email = request == null || request.email() == null ? "" : request.email().strip().toLowerCase(Locale.ROOT);
        String password = request == null || request.password() == null ? "" : request.password();
        Optional<Account> found = jdbc.sql("SELECT * FROM auth_accounts WHERE email = :email").param("email", email)
            .query(AuthService::account).optional();
        if (found.isEmpty()) {
            passwords.matches(password, dummyHash);
            throw loginFailed();
        }
        Account account = found.get();
        Instant now = clock.instant();
        if (account.lockedUntil() != null && now.isBefore(account.lockedUntil()))
            throw new AuthException(423, "ACCOUNT_LOCKED", "비밀번호를 여러 번 틀려 잠시 잠겼어요. 잠시 후 다시 시도해 주세요.",
                Math.max(1, Duration.between(now, account.lockedUntil()).toSeconds()));
        if (!passwords.matches(password, account.passwordHash())) {
            int failures = account.failedLogins() + 1;
            boolean lock = failures >= MAX_LOGIN_FAILURES;
            jdbc.sql("UPDATE auth_accounts SET failed_logins = :failures, locked_until = :until WHERE id = :id")
                .param("failures", lock ? 0 : failures).param("until", lock ? utc(now.plus(LOGIN_LOCK)) : null)
                .param("id", account.id()).update();
            throw loginFailed();
        }
        jdbc.sql("UPDATE auth_accounts SET failed_logins = 0, locked_until = NULL WHERE id = :id").param("id", account.id()).update();
        return new AuthResult(newSession(account.id(), now), new User(account.id(), account.name(), account.email()));
    }

    public User me(String authorization) {
        Instant now = clock.instant();
        return jdbc.sql("""
            SELECT a.* FROM auth_sessions s JOIN auth_accounts a ON a.id = s.account_id
            WHERE s.token_hash = :token AND s.expires_at > :now""")
            .param("token", tokenHash(authorization)).param("now", utc(now))
            .query(AuthService::account).optional()
            .map(a -> new User(a.id(), a.name(), a.email()))
            .orElseThrow(AuthService::unauthorized);
    }

    public void logout(String authorization) {
        jdbc.sql("DELETE FROM auth_sessions WHERE token_hash = :token").param("token", tokenHash(authorization)).update();
    }

    // ---------- helpers ----------

    private int sendsAllowed(Pending pending, Instant now) {
        Instant next = pending.lastSentAt().plus(RESEND_COOLDOWN);
        if (now.isBefore(next))
            throw new AuthException(429, "RESEND_TOO_SOON", "잠시 후 다시 받을 수 있어요.",
                Math.max(1, Duration.between(now, next).toSeconds()));
        if (!now.isBefore(pending.windowStart().plus(SEND_WINDOW))) return 0;
        if (pending.sendCount() >= MAX_SENDS_PER_WINDOW) {
            Instant reopen = pending.windowStart().plus(SEND_WINDOW);
            throw new AuthException(429, "TOO_MANY_CODES", "인증 메일을 너무 많이 요청했어요. 잠시 후 다시 시도해 주세요.",
                Math.max(1, Duration.between(now, reopen).toSeconds()));
        }
        return pending.sendCount();
    }

    private void deliver(String email, String name, String code, Instant sentAt) {
        try {
            mailer.sendSignupCode(email, name, code);
        } catch (RuntimeException e) {
            log.error("Signup code mail to {} failed", email, e);
            // Let the user retry at once instead of waiting out the cooldown for a mail that never left.
            jdbc.sql("UPDATE auth_pending_signups SET last_sent_at = :sent WHERE email = :email")
                .param("sent", utc(sentAt.minus(RESEND_COOLDOWN))).param("email", email).update();
            throw new AuthException(503, "MAIL_FAILED", "인증 메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
    }

    private SignupStarted started(String email) {
        return new SignupStarted(email, CODE_TTL.toSeconds(), RESEND_COOLDOWN.toSeconds());
    }

    private String newSession(long accountId, Instant now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        jdbc.sql("DELETE FROM auth_sessions WHERE account_id = :id AND expires_at <= :now")
            .param("id", accountId).param("now", utc(now)).update();
        jdbc.sql("INSERT INTO auth_sessions (token_hash, account_id, created_at, expires_at) VALUES (:token, :id, :now, :expires)")
            .param("token", sha256(token)).param("id", accountId).param("now", utc(now)).param("expires", utc(now.plus(SESSION_TTL))).update();
        return token;
    }

    private String newCode() { return String.format("%04d", random.nextInt(10_000)); }

    private boolean accountExists(String email) {
        return jdbc.sql("SELECT COUNT(*) FROM auth_accounts WHERE email = :email").param("email", email).query(Long.class).single() > 0;
    }

    private Optional<Pending> pending(String email) {
        return jdbc.sql("SELECT * FROM auth_pending_signups WHERE email = :email").param("email", email)
            .query((rs, n) -> new Pending(rs.getString("name"), rs.getString("password_hash"), rs.getString("code_hash"),
                instant(rs, "code_expires_at"), rs.getInt("attempts"), instant(rs, "last_sent_at"),
                instant(rs, "send_window_started_at"), rs.getInt("send_count"), instant(rs, "privacy_agreed_at")))
            .optional();
    }

    private static Account account(ResultSet rs, int row) throws SQLException {
        return new Account(rs.getLong("id"), rs.getString("email"), rs.getString("name"), rs.getString("password_hash"),
            rs.getInt("failed_logins"), instant(rs, "locked_until"));
    }

    static String email(String value) {
        String email = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) throw invalid("이메일을 입력해 주세요.");
        if (email.length() > 254 || !EMAIL.matcher(email).matches()) throw invalid("이메일 형식을 확인해 주세요.");
        return email;
    }

    static String name(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isEmpty()) throw invalid("이름을 입력해 주세요.");
        if (name.codePointCount(0, name.length()) > 30) throw invalid("이름은 30자까지 입력할 수 있어요.");
        if (name.chars().anyMatch(Character::isISOControl)) throw invalid("이름에 쓸 수 없는 글자가 있어요.");
        return name;
    }

    static String password(String value) {
        String password = value == null ? "" : value;
        if (password.codePointCount(0, password.length()) < 8) throw invalid("비밀번호는 8자 이상 입력해 주세요.");
        if (password.length() > 64) throw invalid("비밀번호는 64자까지 입력할 수 있어요.");
        if (password.isBlank()) throw invalid("비밀번호를 입력해 주세요.");
        return password;
    }

    private String tokenHash(String authorization) {
        if (authorization == null || !TOKEN.matcher(authorization).matches()) throw unauthorized();
        return sha256(authorization.substring(7));
    }

    private static String codeHash(String email, String code) { return sha256(email + ":" + code); }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static LocalDateTime utc(Instant instant) { return LocalDateTime.ofInstant(instant, ZoneOffset.UTC); }
    private static Instant instant(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    private static AuthException invalid(String message) { return new AuthException(400, "INVALID_INPUT", message); }
    private static AuthException emailTaken() { return new AuthException(409, "EMAIL_TAKEN", "이미 가입된 이메일이에요. 로그인해 주세요."); }
    private static AuthException signupNotFound() { return new AuthException(404, "SIGNUP_NOT_FOUND", "회원가입을 처음부터 다시 진행해 주세요."); }
    private static AuthException loginFailed() { return new AuthException(401, "LOGIN_FAILED", "이메일 또는 비밀번호가 맞지 않아요."); }
    private static AuthException unauthorized() { return new AuthException(401, "UNAUTHORIZED", "다시 로그인해 주세요."); }

    private record Pending(String name, String passwordHash, String codeHash, Instant codeExpiresAt, int attempts,
                           Instant lastSentAt, Instant windowStart, int sendCount, Instant privacyAgreedAt) { }
    private record Account(long id, String email, String name, String passwordHash, int failedLogins, Instant lockedUntil) { }
}
