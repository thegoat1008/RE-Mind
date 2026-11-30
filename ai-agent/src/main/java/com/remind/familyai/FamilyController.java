package com.remind.familyai;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("family-demo")
@RequestMapping("/api/family-ai")
public class FamilyController {
    private static final String RATE = FamilyController.class.getName() + ".rate";
    private final FamilyService service;
    private final Clock clock;

    public FamilyController(FamilyService service, Clock clock) { this.service = service; this.clock = clock; }

    @GetMapping("/state")
    public Models.View state(HttpServletRequest request) {
        guardOrigin(request);
        return service.view(request.getSession());
    }

    @PostMapping("/chat")
    public Models.ChatResponse chat(HttpServletRequest request, @Valid @RequestBody Models.ChatRequest body) {
        guardOrigin(request);
        HttpSession session = request.getSession();
        synchronized (session) { rateLimit(session); return service.chat(session, body); }
    }

    @PostMapping("/proposals/{id}/confirm")
    public Models.ConfirmResponse confirm(HttpServletRequest request, @PathVariable String id, @RequestBody Models.ConfirmRequest body) {
        guardOrigin(request);
        return service.confirm(request.getSession(), id, body);
    }

    @PostMapping("/batches/{requestId}/confirm")
    public Models.ConfirmResponse confirmBatch(HttpServletRequest request, @PathVariable String requestId, @RequestBody Models.ConfirmRequest body) {
        guardOrigin(request);
        return service.confirmBatch(request.getSession(), requestId, body);
    }

    @DeleteMapping("/session")
    public ResponseEntity<Void> reset(HttpServletRequest request) {
        guardOrigin(request);
        HttpSession session = request.getSession(false);
        if (session != null) synchronized (session) { session.invalidate(); }
        return ResponseEntity.noContent().build();
    }

    private void guardOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if ("cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) throw denied();
        if (origin == null) return; // Same-origin GETs and local CLI clients can omit Origin.
        try {
            URI uri = URI.create(origin);
            int port = uri.getPort() >= 0 ? uri.getPort() : "https".equals(uri.getScheme()) ? 443 : 80;
            if (uri.getScheme() == null || !Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null ||
                !Set.of("localhost", "127.0.0.1", "[::1]", "::1").contains(uri.getHost()) ||
                port != request.getServerPort() || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null ||
                (uri.getRawPath() != null && !uri.getRawPath().isEmpty())) throw denied();
        } catch (IllegalArgumentException e) { throw denied(); }
    }
    @SuppressWarnings("unchecked")
    private void rateLimit(HttpSession session) {
        ArrayDeque<Long> requests = (ArrayDeque<Long>) session.getAttribute(RATE);
        if (requests == null) { requests = new ArrayDeque<>(); session.setAttribute(RATE, requests); }
        long now = clock.millis();
        while (!requests.isEmpty() && requests.peekFirst() <= now - 60_000) requests.removeFirst();
        if (requests.size() >= 12) throw new Problem(429, "RATE_LIMITED", "요청이 많습니다. 잠시 후 다시 시도해 주세요.", true);
        requests.addLast(now);
    }
    private Problem denied() { return new Problem(403, "ORIGIN_DENIED", "로컬 앱 화면에서 요청해 주세요.", false); }
}
