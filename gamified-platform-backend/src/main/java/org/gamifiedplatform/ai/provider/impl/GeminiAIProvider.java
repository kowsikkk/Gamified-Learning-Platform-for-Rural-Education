package org.gamifiedplatform.ai.provider.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Component("geminiAIProvider")
public class GeminiAIProvider implements AIProvider {

    private static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    private static final String GEMINI_ENDPOINT_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";

    @Value("${ai.external.enabled:false}")
    private boolean externalAiEnabled = true;

    @Value("${gemini.api-key:}")
    private String apiKey;

    @Value("${gemini.model:" + DEFAULT_MODEL + "}")
    private String model;

    @Value("${gemini.max-retries:1}")
    private int maxRetries = 1;

    private final RuleBasedEducationalAIProvider fallbackProvider;
    private final ResponseParser responseParser;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public GeminiAIProvider(RuleBasedEducationalAIProvider fallbackProvider,
                            ResponseParser responseParser,
                            RestTemplateBuilder restTemplateBuilder) {
        this.fallbackProvider = fallbackProvider;
        this.responseParser = responseParser;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(java.time.Duration.ofMillis(5000))
                .setReadTimeout(java.time.Duration.ofMillis(12000))
                .build();
    }

    @Override
    public String getProviderName() {
        return "GoogleGeminiAI";
    }

    @Override
    public boolean isAvailable() {
        return externalAiEnabled && apiKey != null && !apiKey.trim().isEmpty() && !apiKey.startsWith("YOUR_");
    }

    @Override
    public AIChatResponseDto generateChatAnswer(AIChatRequestDto request, String prompt) {
        String generatedText = callGeminiApi(prompt);
        if (generatedText != null) {
            return AIChatResponseDto.builder()
                    .answer(generatedText)
                    .relatedTips(List.of(
                            "Try connecting this concept with your everyday village surroundings!",
                            "Complete the lesson game to test your mastery."
                    ))
                    .studentClass(request.getStudentClass())
                    .lessonId(request.getLessonId())
                    .language(request.getLanguage())
                    .provider(getProviderName())
                    .fallbackUsed(false)
                    .timestamp(java.time.LocalDateTime.now())
                    .build();
        }

        AIChatResponseDto fallback = fallbackProvider.generateChatAnswer(request, prompt);
        fallback.setProvider(fallbackProvider.getProviderName());
        fallback.setFallbackUsed(true);
        return fallback;
    }

    @Override
    public StoryResponseDto generateStory(StoryRequestDto request, String prompt) {
        String jsonPrompt = prompt + "\nRespond with STRICT JSON format: {\"title\":\"...\", \"characters\":[\"...\"], \"storyText\":\"...\", \"learningObjective\":\"...\", \"examples\":[\"...\"], \"moral\":\"...\", \"summary\":\"...\"}";
        String text = callGeminiApi(jsonPrompt);
        if (text != null) {
            StoryResponseDto parsed = responseParser.parseStory(text);
            if (parsed != null) {
                parsed.setClassLevel("Class " + (request.getStudentClass() != null ? request.getStudentClass() : "5"));
                parsed.setLanguage(request.getLanguage());
                parsed.setProvider(getProviderName());
                parsed.setFallbackUsed(false);
                return parsed;
            }
            log.warn("Gemini story response could not be parsed for model '{}'. Falling back to {}.",
                    resolveModelName(), fallbackProvider.getProviderName());
        }

        StoryResponseDto fallback = fallbackProvider.generateStory(request, prompt);
        fallback.setProvider(fallbackProvider.getProviderName());
        fallback.setFallbackUsed(true);
        return fallback;
    }

    @Override
    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto request, String prompt) {
        String jsonPrompt = prompt + "\nRespond with STRICT JSON array of objects: [{\"question\":\"...\", \"option1\":\"...\", \"option2\":\"...\", \"option3\":\"...\", \"option4\":\"...\", \"correctAnswer\":\"...\", \"explanation\":\"...\", \"difficulty\":\"" + request.getDifficulty() + "\", \"xpReward\":20}]";
        String text = callGeminiApi(jsonPrompt);
        if (text != null) {
            List<GeneratedQuestionDto> parsed = responseParser.parseAndValidateQuestions(text, request, Set.of());
            if (parsed != null && !parsed.isEmpty()) {
                for (GeneratedQuestionDto q : parsed) {
                    q.setProvider(getProviderName());
                    q.setFallbackUsed(false);
                }
                return parsed;
            }
            log.warn("Gemini question generation response could not be parsed for model '{}'. Falling back to {}.",
                    resolveModelName(), fallbackProvider.getProviderName());
        }

        List<GeneratedQuestionDto> fallback = fallbackProvider.generateQuestions(request, prompt);
        for (GeneratedQuestionDto q : fallback) {
            q.setProvider(fallbackProvider.getProviderName());
            q.setFallbackUsed(true);
        }
        return fallback;
    }

    /**
     * Executes a generateContent request against the configured Gemini model using header-based authentication.
     *
     * @return extracted generated text, or {@code null} when Gemini is unavailable or the request fails.
     */
    private String callGeminiApi(String promptText) {
        if (!externalAiEnabled) {
            log.debug("External Gemini AI is disabled (ai.external.enabled=false). Using {}.",
                    fallbackProvider.getProviderName());
            return null;
        }
        if (!isAvailable()) {
            log.warn("Gemini API key is not configured. Using fallback provider {}.",
                    fallbackProvider.getProviderName());
            return null;
        }

        String targetModel = resolveModelName();
        String url = String.format(GEMINI_ENDPOINT_TEMPLATE, targetModel);
        Map<String, Object> reqBody = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", promptText))))
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey.trim());
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(reqBody, headers);

        int attempts = Math.max(1, maxRetries + 1);
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
                if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                    log.error("Gemini API returned non-success status {} or empty body for model '{}' (attempt {}/{}). Using fallback provider {}.",
                            response.getStatusCode().value(), targetModel, attempt, attempts, fallbackProvider.getProviderName());
                    if (response.getStatusCode().is5xxServerError() && attempt < attempts) continue;
                    return null;
                }

                String generatedText = extractTextFromGeminiResponse(response.getBody());
                if (generatedText == null || generatedText.trim().isEmpty()) {
                    log.warn("Gemini API returned HTTP {} for model '{}' without candidate text. Using fallback provider {}.",
                            response.getStatusCode().value(), targetModel, fallbackProvider.getProviderName());
                    return null;
                }
                return generatedText.trim();
            } catch (HttpStatusCodeException e) {
                int status = e.getStatusCode().value();
                boolean retryable = (status == 429 || status >= 500) && attempt < attempts;
                log.error("Gemini API request failed for model '{}' with HTTP status {} (attempt {}/{}): {}.",
                        targetModel, status, attempt, attempts, extractSafeErrorMessage(e));
                if (!retryable) return null;
            } catch (RestClientException e) {
                log.error("Gemini API request failed for model '{}' due to client/network error ({}, attempt {}/{}).",
                        targetModel, e.getClass().getSimpleName(), attempt, attempts);
                if (attempt >= attempts) return null;
            } catch (Exception e) {
                log.error("Unexpected error calling Gemini API for model '{}' ({}). Using fallback provider {}.",
                        targetModel, e.getClass().getSimpleName(), fallbackProvider.getProviderName());
                return null;
            }
        }
        return null;
    }

    private String resolveModelName() {
        if (model == null || model.trim().isEmpty()) {
            return DEFAULT_MODEL;
        }
        String trimmed = model.trim();
        return trimmed.startsWith("models/") ? trimmed.substring("models/".length()) : trimmed;
    }

    private String extractSafeErrorMessage(HttpStatusCodeException e) {
        String body = e.getResponseBodyAsString();
        if (body != null && !body.trim().isEmpty()) {
            try {
                JsonNode root = objectMapper.readTree(body);
                JsonNode errorNode = root.path("error");
                String status = errorNode.path("status").asText("");
                String message = errorNode.path("message").asText("");
                String combined = (!status.isEmpty() && !message.isEmpty())
                        ? status + " - " + message
                        : (!message.isEmpty() ? message : status);
                if (!combined.isEmpty()) {
                    return redactApiKey(combined);
                }
            } catch (Exception ignored) {
                // Fall back to HTTP status text when error body is not JSON
            }
        }
        String statusText = e.getStatusText();
        return (statusText != null && !statusText.isEmpty()) ? statusText : "HTTP request failed";
    }

    private String redactApiKey(String text) {
        if (text == null || apiKey == null || apiKey.trim().isEmpty()) {
            return text;
        }
        return text.replace(apiKey.trim(), "[REDACTED]");
    }

    @SuppressWarnings("unchecked")
    private String extractTextFromGeminiResponse(Map responseBody) {
        try {
            List<Map> candidates = (List<Map>) responseBody.get("candidates");
            if (candidates != null && !candidates.isEmpty()) {
                Map content = (Map) candidates.get(0).get("content");
                if (content != null) {
                    List<Map> parts = (List<Map>) content.get("parts");
                    if (parts != null && !parts.isEmpty()) {
                        Object text = parts.get(0).get("text");
                        return text instanceof String ? (String) text : null;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to extract text from Gemini response ({}).", e.getClass().getSimpleName());
        }
        return null;
    }
}
