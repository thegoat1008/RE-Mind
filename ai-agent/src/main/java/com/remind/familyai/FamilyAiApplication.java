package com.remind.familyai;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.json.JsonMapper;

@SpringBootApplication
public class FamilyAiApplication {
    public static void main(String[] args) { SpringApplication.run(FamilyAiApplication.class, args); }
    @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Seoul")); }
    @Bean KnowledgeBase knowledgeBase(@Value("${ai.knowledge-dir:}") String directory) {
        JsonMapper json = JsonMapper.builder().build();
        return directory.isBlank() ? new KnowledgeBase(json) : new KnowledgeBase(json, Path.of(directory));
    }
    @Bean @Profile("family-demo") Planner planner(@Value("${ai.provider}") String provider,
                          @Value("${ai.gemini.key}") String key,
                          @Value("${ai.gemini.model}") String model) {
        return switch (provider) {
            case "demo" -> new DemoPlanner();
            case "gemini" -> new GeminiPlanner(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                JsonMapper.builder().build(), URI.create("https://generativelanguage.googleapis.com/v1beta/"),
                key, model, Duration.ofSeconds(25));
            default -> throw new IllegalArgumentException("AI_PROVIDER must be demo or gemini");
        };
    }
    @Bean @Profile("family-demo") FamilyService familyService(Planner planner, KnowledgeBase knowledge, Clock clock) {
        return new FamilyService(planner, knowledge, clock);
    }
    @Bean ChatbotGateway chatbotGateway(@Value("${ai.gemini.key}") String key, @Value("${ai.gemini.model}") String model) {
        return new GeminiChatbotGateway(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
            JsonMapper.builder().build(), URI.create("https://generativelanguage.googleapis.com/v1beta/"),
            key, model, Duration.ofSeconds(25));
    }
    @Bean ChatbotService chatbotService(ChatbotGateway gateway, KnowledgeBase knowledge, Clock clock) {
        return new ChatbotService(gateway, knowledge, clock);
    }
}
