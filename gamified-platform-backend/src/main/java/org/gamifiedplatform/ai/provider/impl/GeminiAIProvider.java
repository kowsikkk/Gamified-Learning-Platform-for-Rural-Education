package org.gamifiedplatform.ai.provider.impl;

import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Component("geminiAIProvider")
public class GeminiAIProvider implements AIProvider {

    @Value("${gemini.api-key:}")
    private String apiKey;

    private final RuleBasedEducationalAIProvider fallbackProvider;
    private final ResponseParser responseParser;
    private final RestTemplate restTemplate;

    public GeminiAIProvider(RuleBasedEducationalAIProvider fallbackProvider,
                            ResponseParser responseParser,
                            RestTemplateBuilder restTemplateBuilder) {
        this.fallbackProvider = fallbackProvider;
        this.responseParser = responseParser;
        this.restTemplate = restTemplateBuilder.build();
    }

    @Override
    public String getProviderName() {
        return "GoogleGeminiAI";
    }

    @Override
    public boolean isAvailable() {
        return apiKey != null && !apiKey.trim().isEmpty() && !apiKey.startsWith("YOUR_");
    }

    @Override
    public AIChatResponseDto generateChatAnswer(AIChatRequestDto request, String prompt) {
        if (!isAvailable()) {
            return fallbackProvider.generateChatAnswer(request, prompt);
        }

        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + apiKey;
            Map<String, Object> reqBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(reqBody, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String generatedText = extractTextFromGeminiResponse(response.getBody());
                if (generatedText != null && !generatedText.trim().isEmpty()) {
                    return AIChatResponseDto.builder()
                            .answer(generatedText.trim())
                            .relatedTips(List.of("Try connecting this concept with your everyday village surroundings!", "Complete the lesson game to test your mastery."))
                            .studentClass(request.getStudentClass())
                            .lessonId(request.getLessonId())
                            .language(request.getLanguage())
                            .build();
                }
            }
        } catch (Exception e) {
            log.warn("Gemini API call failed, falling back to local educational AI engine: {}", e.getMessage());
        }

        return fallbackProvider.generateChatAnswer(request, prompt);
    }

    @Override
    public StoryResponseDto generateStory(StoryRequestDto request, String prompt) {
        if (!isAvailable()) {
            return fallbackProvider.generateStory(request, prompt);
        }

        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + apiKey;
            String jsonPrompt = prompt + "\nRespond with STRICT JSON format: {\"title\":\"...\", \"characters\":[\"...\"], \"storyText\":\"...\", \"learningObjective\":\"...\", \"examples\":[\"...\"], \"moral\":\"...\", \"summary\":\"...\"}";

            Map<String, Object> reqBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", jsonPrompt))))
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(reqBody, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String text = extractTextFromGeminiResponse(response.getBody());
                StoryResponseDto parsed = responseParser.parseStory(text);
                if (parsed != null) {
                    parsed.setClassLevel("Class " + (request.getStudentClass() != null ? request.getStudentClass() : "5"));
                    parsed.setLanguage(request.getLanguage());
                    return parsed;
                }
            }
        } catch (Exception e) {
            log.warn("Gemini story generation failed, using local educational engine: {}", e.getMessage());
        }

        return fallbackProvider.generateStory(request, prompt);
    }

    @Override
    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto request, String prompt) {
        if (!isAvailable()) {
            return fallbackProvider.generateQuestions(request, prompt);
        }

        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + apiKey;
            String jsonPrompt = prompt + "\nRespond with STRICT JSON array of objects: [{\"question\":\"...\", \"option1\":\"...\", \"option2\":\"...\", \"option3\":\"...\", \"option4\":\"...\", \"correctAnswer\":\"...\", \"explanation\":\"...\", \"difficulty\":\"" + request.getDifficulty() + "\", \"xpReward\":20}]";

            Map<String, Object> reqBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", jsonPrompt))))
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(reqBody, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String text = extractTextFromGeminiResponse(response.getBody());
                List<GeneratedQuestionDto> parsed = responseParser.parseQuestions(text);
                if (parsed != null && !parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (Exception e) {
            log.warn("Gemini question generation failed, using local educational question engine: {}", e.getMessage());
        }

        return fallbackProvider.generateQuestions(request, prompt);
    }

    @SuppressWarnings("unchecked")
    private String extractTextFromGeminiResponse(Map responseBody) {
        try {
            List<Map> candidates = (List<Map>) responseBody.get("candidates");
            if (candidates != null && !candidates.isEmpty()) {
                Map content = (Map) candidates.get(0).get("content");
                List<Map> parts = (List<Map>) content.get("parts");
                if (parts != null && !parts.isEmpty()) {
                    return (String) parts.get(0).get("text");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to extract text from Gemini response: {}", e.getMessage());
        }
        return null;
    }
}
