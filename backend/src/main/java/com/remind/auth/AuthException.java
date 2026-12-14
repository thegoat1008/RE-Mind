package com.remind.auth;

/** An expected auth failure with an HTTP status, a stable code for the client and a Korean message. */
public class AuthException extends RuntimeException {
    private final int status;
    private final String code;
    private final Long retryAfterSeconds;

    public AuthException(int status, String code, String message) { this(status, code, message, null); }
    public AuthException(int status, String code, String message, Long retryAfterSeconds) {
        super(message);
        this.status = status;
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }
    public int status() { return status; }
    public String code() { return code; }
    public Long retryAfterSeconds() { return retryAfterSeconds; }
}
