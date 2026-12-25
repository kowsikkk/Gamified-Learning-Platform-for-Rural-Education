package org.gamifiedplatform.ai.provider.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.ai.prompt.PromptBuilder;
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

import java.time.Duration;
import java.util.*;

@Slf4j
@Component("geminiAIProvider")
public class GeminiAIProvider implements AIProvider {

    private static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    private static final String GEMINI_ENDPOINT_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";

    @Value("${ai.external.enabled:true}")
    private boolean externalAiEnabled = true;

    @Value("${gemini.api-key:}")
    private String apiKey;

    @Value("${gemini.model:" + DEFAULT_MODEL + "}")
    private String model;

    @Value("${gemini.max-retries:1}")
    private int maxRetries = 1;

    @Value("${ai.quiz.max-schema-retries:1}")
    private int maxSchemaRetries = 1;

    private final RuleBasedEducationalAIProvider fallbackProvider;
    private final ResponseParser responseParser;
    private final PromptBuilder promptBuilder;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public GeminiAIProvider(RuleBasedEducationalAIProvider fallbackProvider,
                            ResponseParser responseParser,
                            RestTemplateBuilder restTemplateBuilder,
                            @Value("${gemini.timeout-ms:12000}") long timeoutMs) {
        this.fallbackProvider = fallbackProvider;
        this.responseParser = responseParser;
        this.promptBuilder = new PromptBuilder();
        long safeTimeout = Math.max(2000L, timeoutMs);
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(Math.min(5000L, safeTimeout)))
                .setReadTimeout(Duration.ofMillis(safeTimeout))
                .build();
    }

    /** Backward-compatible constructor for existing tests calling 3-arg constructor directly. */
    public GeminiAIProvider(RuleBasedEducationalAIProvider fallbackProvider,
                            ResponseParser responseParser,
                            RestTemplateBuilder restTemplateBuilder) {
        this(fallbackProvider, responseParser, restTemplateBuilder, 12000L);
    }

    @Override
    public String getProviderName() {
        return "GoogleGeminiAI";
    }

    public boolean isExternalEnabled() {
        return externalAiEnabled;
    }

    public String getConfiguredModel() {
        return resolveModelName();
    }

    @Override
    public boolean isAvailable() {
        return externalAiEnabled && apiKey != null && !apiKey.trim().isEmpty()
                && !apiKey.startsWith("YOUR_") && !"your_api_key".equalsIgnoreCase(apiKey.trim());
    }

    @Override
    public AIChatResponseDto generateChatAnswer(AIChatRequestDto request, String prompt) {
        GeminiCallResult call = callGeminiApiWithStatus(prompt);
        if (call.text() != null) {
            return AIChatResponseDto.builder()
                    .answer(call.text())
                    .relatedTips(List.of(
                            "ta".equalsIgnoreCase(request.getLanguage())
                                    ? "இந்தக் கருத்தை உங்கள் அன்றாட கிராமப்புற வாழ்க்கையோடு இணைத்துப் பாருங்கள்!"
                                    : "Try connecting this concept with your everyday village surroundings!",
                            "ta".equalsIgnoreCase(request.getLanguage())
                                    ? "விளையாட்டை முடித்து உங்கள் தேர்ச்சியைச் சோதியுங்கள்."
                                    : "Complete the lesson game to test your mastery."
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
        fallback.setFallbackReason(call.errorReason());
        return fallback;
    }

    @Override
    public StoryResponseDto generateStory(StoryRequestDto request, String prompt) {
        String basePrompt = prompt + "\nRespond with STRICT JSON format matching schema: {\"title\":\"...\", \"characters\":[\"...\"], \"storyText\":\"...\", \"learningObjective\":\"...\", \"examples\":[\"...\"], \"moral\":\"...\", \"summary\":\"...\"}";
        String activePrompt = basePrompt;
        String lastFailureReason = null;

        int totalAttempts = 1 + Math.max(0, maxSchemaRetries);
        for (int attempt = 1; attempt <= totalAttempts; attempt++) {
            GeminiCallResult call = callGeminiApiWithStatus(activePrompt);
            if (call.text() == null) {
                lastFailureReason = call.errorReason();
                break;
            }
            ResponseParser.StoryParseResult parsed = responseParser.parseStoryWithValidation(call.text());
            if (parsed.story() != null) {
                StoryResponseDto story = parsed.story();
                story.setClassLevel("Class " + (request.getStudentClass() != null ? request.getStudentClass() : "5"));
                story.setLanguage(request.getLanguage());
                story.setProvider(getProviderName());
                story.setFallbackUsed(false);
                story.setSchemaValidated(true);
                return story;
            }
            lastFailureReason = "Gemini story failed JSON Schema validation: " + parsed.validation().summary();
            log.warn("Gemini story schema validation failed for model '{}' (attempt {}/{}): {}",
                    resolveModelName(), attempt, totalAttempts, parsed.validation().summary());
            if (attempt < totalAttempts) {
                activePrompt = promptBuilder.buildSchemaRepairPrompt(basePrompt, parsed.validation().errors());
            }
        }

        StoryResponseDto fallback = fallbackProvider.generateStory(request, prompt);
        fallback.setProvider(fallbackProvider.getProviderName());
        fallback.setFallbackUsed(true);
        fallback.setFallbackReason(lastFailureReason != null ? lastFailureReason : "Gemini story generation unavailable");
        fallback.setSchemaValidated(false);
        return fallback;
    }

    @Override
    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto request, String prompt) {
        String diff = request.getDifficulty() != null ? request.getDifficulty() : "MEDIUM";
        String qType = request.getQuestionType() != null ? request.getQuestionType() : "MCQ";
        String basePrompt = prompt + "\nRespond with STRICT JSON array matching schema: [{\"question\":\"...\", \"option1\":\"...\", \"option2\":\"...\", \"option3\":\"...\", \"option4\":\"...\", \"correctAnswer\":\"...\", \"explanation\":\"...\", \"questionType\":\"" + qType + "\", \"difficulty\":\"" + diff + "\", \"xpReward\":20}]";
        String activePrompt = basePrompt;
        String lastFailureReason = null;

        int totalAttempts = 1 + Math.max(0, maxSchemaRetries);
        for (int attempt = 1; attempt <= totalAttempts; attempt++) {
            GeminiCallResult call = callGeminiApiWithStatus(activePrompt);
            if (call.text() == null) {
                lastFailureReason = call.errorReason();
                break;
            }
            ResponseParser.QuestionParseResult parsed = responseParser.parseQuestionsWithValidation(call.text(), request, Set.of());
            if (parsed.questions() != null && !parsed.questions().isEmpty()) {
                for (GeneratedQuestionDto q : parsed.questions()) {
                    q.setProvider(getProviderName());
                    q.setFallbackUsed(false);
                    q.setSchemaValidated(true);
                }
                return parsed.questions();
            }
            lastFailureReason = "Gemini quiz output failed JSON Schema validation: " + parsed.validation().summary();
            log.warn("Gemini quiz schema validation failed for model '{}' (attempt {}/{}): {}",
                    resolveModelName(), attempt, totalAttempts, parsed.validation().summary());
            if (attempt < totalAttempts) {
                activePrompt = promptBuilder.buildSchemaRepairPrompt(basePrompt, parsed.validation().errors());
            }
        }

        List<GeneratedQuestionDto> fallback = fallbackProvider.generateQuestions(request, prompt);
        for (GeneratedQuestionDto q : fallback) {
            q.setProvider(fallbackProvider.getProviderName());
            q.setFallbackUsed(true);
            q.setFallbackReason(lastFailureReason != null ? lastFailureReason : "Gemini quiz generation unavailable");
            q.setSchemaValidated(false);
        }
        return fallback;
    }

    private GeminiCallResult callGeminiApiWithStatus(String promptText) {
        if (!externalAiEnabled) {
            return GeminiCallResult.error("External Gemini AI is disabled (AI_EXTERNAL_ENABLED=false).");
        }
        if (!isAvailable()) {
            log.warn("GEMINI_API_KEY is not configured. Using transparent fallback provider {}.",
                    fallbackProvider.getProviderName());
            return GeminiCallResult.error("GEMINI_API_KEY is not configured on the backend server.");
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
        String lastError = "Gemini API request failed.";
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
                if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                    lastError = "Gemini API returned HTTP " + response.getStatusCode().value() + " for model '" + targetModel + "'.";
                    log.error("{} (attempt {}/{}).", lastError, attempt, attempts);
                    if (response.getStatusCode().is5xxServerError() && attempt < attempts) continue;
                    return GeminiCallResult.error(lastError);
                }

                String generatedText = extractTextFromGeminiResponse(response.getBody());
                if (generatedText == null || generatedText.trim().isEmpty()) {
                    lastError = "Gemini API returned empty candidate text for model '" + targetModel + "'.";
                    log.warn(lastError);
                    return GeminiCallResult.error(lastError);
                }
                return GeminiCallResult.ok(generatedText.trim());
            } catch (HttpStatusCodeException e) {
                int status = e.getStatusCode().value();
                String detail = extractSafeErrorMessage(e);
                lastError = "Gemini API HTTP " + status + " for model '" + targetModel + "': " + detail;
                boolean retryable = (status == 429 || status >= 500) && attempt < attempts;
                log.error("{} (attempt {}/{}).", lastError, attempt, attempts);
                if (!retryable) return GeminiCallResult.error(lastError);
            } catch (RestClientException e) {
                lastError = "Gemini API unreachable or timed out (" + e.getClass().getSimpleName() + ").";
                log.error("{} (model '{}', attempt {}/{}).", lastError, targetModel, attempt, attempts);
                if (attempt >= attempts) return GeminiCallResult.error(lastError);
            } catch (Exception e) {
                lastError = "Unexpected Gemini API error (" + e.getClass().getSimpleName() + ").";
                log.error("{} (model '{}').", lastError, targetModel);
                return GeminiCallResult.error(lastError);
            }
        }
        return GeminiCallResult.error(lastError);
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
            } catch (Exception ignored) {}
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

    private record GeminiCallResult(String text, String errorReason) {
        static GeminiCallResult ok(String text) { return new GeminiCallResult(text, null); }
        static GeminiCallResult error(String reason) { return new GeminiCallResult(null, reason); }
    }
}
