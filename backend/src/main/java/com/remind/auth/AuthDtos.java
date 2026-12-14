package com.remind.auth;

/** Request and response bodies for /api/auth. */
public final class AuthDtos {
    private AuthDtos() { }

    public record SignupRequest(String name, String email, String password, Boolean privacyAgreed) { }
    public record EmailRequest(String email) { }
    public record VerifyRequest(String email, String code) { }
    public record LoginRequest(String email, String password) { }

    /** The code was mailed; the client may resend after {@code resendAfterSeconds}. */
    public record SignupStarted(String email, long codeExpiresInSeconds, long resendAfterSeconds) { }
    public record User(long id, String name, String email) { }
    public record AuthResult(String token, User user) { }
    public record ApiError(String code, String message, Long retryAfterSeconds) { }
}
