package com.remind.familyai;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {
    private static final String RATE = ChatbotController.class.getName() + ".rate";
    private final ChatbotService service;
    private final Clock clock;

    public ChatbotController(ChatbotService service, Clock clock) { this.service = service; this.clock = clock; }

    @GetMapping("/config")
    public ChatbotDtos.Config config(HttpServletRequest request) {
        guardOrigin(request);
        return service.config();
    }
    @GetMapping("/conversation")
    public ChatbotDtos.Detail detail(HttpServletRequest request) {
        guardOrigin(request);
        return service.detail(request.getSession());
    }
    @PostMapping("/chat")
    public ChatbotDtos.Response chat(HttpServletRequest request, @Valid @RequestBody ChatbotDtos.Request body) {
        guardOrigin(request);
        HttpSession session = request.getSession();
        synchronized (session) { rateLimit(session); return service.chat(session, body); }
    }
    @DeleteMapping("/conversation")
    public ResponseEntity<Void> reset(HttpServletRequest request) {
        guardOrigin(request);
        HttpSession session = request.getSession(false);
        if (session != null) service.reset(session);
        return ResponseEntity.noContent().build();
    }

    private static void guardOrigin(HttpServletRequest request) {
        if ("cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) throw denied();
        String origin = request.getHeader("Origin");
        if (origin == null) return;
        try {
            URI uri = URI.create(origin);
            int port = uri.getPort() >= 0 ? uri.getPort() : "https".equals(uri.getScheme()) ? 443 : 80;
            if (uri.getScheme() == null || !Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null ||
                !Set.of("localhost", "127.0.0.1", "[::1]", "::1").contains(uri.getHost()) ||
                port != request.getServerPort() || uri.getRawUserInfo() != null || uri.getRawQuery() != null ||
                uri.getRawFragment() != null || (uri.getRawPath() != null && !uri.getRawPath().isEmpty())) throw denied();
        } catch (IllegalArgumentException e) { throw denied(); }
    }
    @SuppressWarnings("unchecked")
    private void rateLimit(HttpSession session) {
        ArrayDeque<Long> timestamps = (ArrayDeque<Long>) session.getAttribute(RATE);
        if (timestamps == null) { timestamps = new ArrayDeque<>(); session.setAttribute(RATE, timestamps); }
        long now = clock.millis();
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= now - 60_000) timestamps.removeFirst();
        if (timestamps.size() >= 12)
            throw new Problem(429, "RATE_LIMITED", "요청이 많습니다. 잠시 후 다시 시도해 주세요.", true);
        timestamps.addLast(now);
    }
    private static Problem denied() {
        return new Problem(403, "ORIGIN_DENIED", "로컬 앱 화면에서 요청해 주세요.", false);
    }
}
