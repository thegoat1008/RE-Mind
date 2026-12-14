package com.remind.auth;

import static com.remind.auth.AuthDtos.*;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@ConditionalOnProperty(name = "auth.enabled", havingValue = "true")
public class AuthController {
    private final AuthService service;
    AuthController(AuthService service) { this.service = service; }

    /** Step 1: name, e-mail, password, privacy consent; mails a 4-digit code to that e-mail. */
    @PostMapping("/signup") @ResponseStatus(HttpStatus.ACCEPTED)
    SignupStarted signup(@RequestBody SignupRequest body) { return service.startSignup(body); }

    @PostMapping("/signup/resend") @ResponseStatus(HttpStatus.ACCEPTED)
    SignupStarted resend(@RequestBody EmailRequest body) { return service.resendCode(body); }

    /** Step 2: the code from the mail creates the account and logs in. */
    @PostMapping("/signup/verify") @ResponseStatus(HttpStatus.CREATED)
    AuthResult verify(@RequestBody VerifyRequest body) { return service.verifySignup(body); }

    @PostMapping("/login")
    AuthResult login(@RequestBody LoginRequest body) { return service.login(body); }

    @GetMapping("/me")
    User me(@RequestHeader(value = "Authorization", required = false) String auth) { return service.me(auth); }

    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@RequestHeader(value = "Authorization", required = false) String auth) { service.logout(auth); }
}
