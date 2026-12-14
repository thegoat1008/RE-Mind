package com.remind.auth;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Local settings page API for the account that sends signup mail. Only for screens opened on this PC:
 * the connection must be loopback (the backend listens on 127.0.0.1), the Vite proxy's X-Forwarded-For
 * (xfwd in vite.config.js) must name a loopback client, and host/origin must be localhost or 127.0.0.1.
 * Other devices on the Wi-Fi that use the app through Vite are therefore refused.
 */
@RestController
@RequestMapping("/api/auth/admin/mail")
@ConditionalOnProperty(name = "auth.enabled", havingValue = "true")
public class AuthMailController {
    private static final Set<String> LOCAL_NAMES = Set.of("localhost", "127.0.0.1", "::1", "[::1]");
    private final MailSettingsService mail;
    AuthMailController(MailSettingsService mail) { this.mail = mail; }

    @GetMapping
    MailSettingsService.Status status(HttpServletRequest request) { requireLocal(request); return mail.status(); }

    @PutMapping
    MailSettingsService.Status save(HttpServletRequest request, @RequestBody MailSettingsService.Update body) {
        requireLocal(request);
        return mail.save(body);
    }

    @DeleteMapping
    MailSettingsService.Status clear(HttpServletRequest request) { requireLocal(request); return mail.clear(); }

    @PostMapping("/test") @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, String> test(HttpServletRequest request, @RequestBody AuthDtos.EmailRequest body) {
        requireLocal(request);
        mail.sendTest(body == null ? null : body.email());
        return Map.of("sentTo", AuthService.email(body.email()));
    }

    static void requireLocal(HttpServletRequest request) {
        if (!loopback(request.getRemoteAddr()) || !localName(request.getServerName())) throw denied();
        // Through the Vite proxy (xfwd) the last X-Forwarded-For entry is the real client; earlier entries can be forged.
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null) {
            String[] hops = forwarded.split(",");
            if (!loopback(hops[hops.length - 1].strip())) throw denied();
        }
        String origin = request.getHeader("Origin");
        if (origin != null) {
            try {
                if (!localName(URI.create(origin).getHost())) throw denied();
            } catch (IllegalArgumentException e) {
                throw denied();
            }
        }
    }

    private static boolean localName(String host) { return host != null && LOCAL_NAMES.contains(host.toLowerCase(Locale.ROOT)); }

    private static boolean loopback(String address) {
        if (address == null || !address.matches("[0-9a-fA-F:.]+")) return false;
        try { return InetAddress.getByName(address).isLoopbackAddress(); }
        catch (UnknownHostException e) { return false; }
    }

    private static AuthException denied() {
        return new AuthException(403, "LOCAL_ONLY", "메일 설정은 서버가 켜진 PC에서 http://127.0.0.1:5180/mail-settings.html 로 열어 주세요.");
    }
}
