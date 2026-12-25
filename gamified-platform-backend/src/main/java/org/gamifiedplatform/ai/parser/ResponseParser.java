package org.gamifiedplatform.ai.parser;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.ai.validation.JsonSchemaValidator;
import org.gamifiedplatform.ai.validation.JsonSchemaValidator.ValidationResult;
import org.gamifiedplatform.dto.GeneratedQuestionDto;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.gamifiedplatform.dto.StoryResponseDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Parses and validates AI-generated quiz and story JSON payloads using formal Draft-07
 * JSON Schema validation plus semantic & safety checks.
 */
@Slf4j
@Component
public class ResponseParser {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JsonSchemaValidator schemaValidator;

    @Autowired
    public ResponseParser(JsonSchemaValidator schemaValidator) {
        this.schemaValidator = schemaValidator;
    }

    /** Convenience constructor for unit tests instantiated without Spring DI. */
    public ResponseParser() {
        this(new JsonSchemaValidator());
    }

    public List<GeneratedQuestionDto> parseQuestions(String rawJson) {
        return parseAndValidateQuestions(rawJson, null, Set.of());
    }

    public QuestionParseResult parseQuestionsWithValidation(String rawJson,
                                                          QuestionGenerateRequestDto req,
                                                          Set<String> existingQuestions) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new QuestionParseResult(List.of(), ValidationResult.fail("Empty AI quiz response."));
        }

        try {
            String cleanJson = stripMarkdownFences(rawJson);
            String jsonSlice = extractJsonPayload(cleanJson);
            if (jsonSlice == null) {
                return new QuestionParseResult(List.of(), ValidationResult.fail("No JSON array/object found in AI response."));
            }

            JsonNode root = objectMapper.readTree(jsonSlice);
            String arrayJson;
            JsonNode arrayNode;
            if (root.isArray()) {
                arrayNode = root;
                arrayJson = jsonSlice;
            } else if (root.isObject() && root.has("questions") && root.get("questions").isArray()) {
                arrayNode = root.get("questions");
                arrayJson = arrayNode.toString();
            } else {
                return new QuestionParseResult(List.of(), ValidationResult.fail("AI response must be a JSON array of question objects."));
            }

            // 1. Formal Draft-07 JSON Schema validation
            ValidationResult schemaResult = schemaValidator.validateQuizJson(arrayJson);
            if (!schemaResult.valid()) {
                log.warn("AI quiz JSON failed formal schema validation: {}", schemaResult.summary());
                return new QuestionParseResult(List.of(), schemaResult);
            }

            // 2. Semantic & safety validation
            ValidationResult semanticResult = schemaValidator.validateQuizNodeSafetyAndSemantics(arrayNode);
            if (!semanticResult.valid()) {
                log.warn("AI quiz JSON failed semantic/safety validation: {}", semanticResult.summary());
                return new QuestionParseResult(List.of(), semanticResult);
            }

            List<GeneratedQuestionDto> parsed = objectMapper.readValue(arrayJson, new TypeReference<>() {});
            List<GeneratedQuestionDto> normalized = validateAndNormalizeQuestions(parsed, req, existingQuestions);
            for (GeneratedQuestionDto q : normalized) {
                q.setSchemaValidated(true);
            }
            if (normalized.isEmpty()) {
                return new QuestionParseResult(List.of(), ValidationResult.fail("All generated questions were rejected as duplicates or invalid."));
            }
            return new QuestionParseResult(normalized, ValidationResult.pass());
        } catch (Exception e) {
            return new QuestionParseResult(List.of(), ValidationResult.fail("Malformed JSON syntax: " + e.getMessage()));
        }
    }

    public List<GeneratedQuestionDto> parseAndValidateQuestions(String rawJson,
                                                                QuestionGenerateRequestDto req,
                                                                Set<String> existingQuestions) {
        return parseQuestionsWithValidation(rawJson, req, existingQuestions).questions();
    }

    public List<GeneratedQuestionDto> validateAndNormalizeQuestions(List<GeneratedQuestionDto> rawList,
                                                                    QuestionGenerateRequestDto req,
                                                                    Set<String> existingQuestions) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }

        String defaultType = req != null && req.getQuestionType() != null
                ? req.getQuestionType().trim().toUpperCase(Locale.ROOT)
                : "MCQ";
        String defaultDiff = req != null && req.getDifficulty() != null
                ? normalizeDifficulty(req.getDifficulty())
                : "MEDIUM";
        int maxCount = req != null && req.getNumberOfQuestions() != null
                ? Math.min(Math.max(1, req.getNumberOfQuestions()), 10)
                : 10;

        Set<String> seenNormalizedQuestions = new HashSet<>();
        if (existingQuestions != null) {
            existingQuestions.stream()
                    .filter(Objects::nonNull)
                    .map(this::normalizeQuestionKey)
                    .forEach(seenNormalizedQuestions::add);
        }

        List<GeneratedQuestionDto> validated = new ArrayList<>();
        for (GeneratedQuestionDto q : rawList) {
            if (q == null || isBlank(q.getQuestion()) || isBlank(q.getCorrectAnswer())) {
                continue;
            }
            if (schemaValidator.containsUnsafeContent(q.getQuestion())
                    || schemaValidator.containsUnsafeContent(q.getCorrectAnswer())
                    || schemaValidator.containsUnsafeContent(q.getExplanation())) {
                continue;
            }

            String qText = q.getQuestion().trim();
            String key = normalizeQuestionKey(qText);
            if (!seenNormalizedQuestions.add(key)) {
                continue; // Reject duplicate question
            }

            String qType = !isBlank(q.getQuestionType())
                    ? q.getQuestionType().trim().toUpperCase(Locale.ROOT)
                    : defaultType;
            String difficulty = !isBlank(q.getDifficulty())
                    ? normalizeDifficulty(q.getDifficulty())
                    : defaultDiff;

            String o1 = safeTrim(q.getOption1());
            String o2 = safeTrim(q.getOption2());
            String o3 = safeTrim(q.getOption3());
            String o4 = safeTrim(q.getOption4());
            if (schemaValidator.containsUnsafeContent(o1) || schemaValidator.containsUnsafeContent(o2)
                    || schemaValidator.containsUnsafeContent(o3) || schemaValidator.containsUnsafeContent(o4)) {
                continue;
            }
            String ans = q.getCorrectAnswer().trim();

            if ("TRUE_FALSE".equals(qType)) {
                o1 = "True";
                o2 = "False";
                o3 = "";
                o4 = "";
                if ("true".equalsIgnoreCase(ans) || "t".equalsIgnoreCase(ans)) {
                    ans = "True";
                } else if ("false".equalsIgnoreCase(ans) || "f".equalsIgnoreCase(ans)) {
                    ans = "False";
                } else {
                    continue;
                }
            } else if ("MCQ".equals(qType)) {
                if (isBlank(o1) || isBlank(o2) || isBlank(o3) || isBlank(o4)) {
                    continue;
                }
                List<String> opts = List.of(o1, o2, o3, o4);
                Set<String> distinctOpts = new HashSet<>();
                opts.forEach(opt -> distinctOpts.add(opt.toLowerCase(Locale.ROOT)));
                if (distinctOpts.size() < 4) {
                    continue;
                }
                String resolvedAns = resolveMcqAnswer(ans, opts);
                if (resolvedAns == null) {
                    continue;
                }
                ans = resolvedAns;
            }

            int xp = (q.getXpReward() != null && q.getXpReward() >= 5 && q.getXpReward() <= 100)
                    ? q.getXpReward()
                    : ("HARD".equals(difficulty) ? 30 : "EASY".equals(difficulty) ? 10 : 20);

            String explanation = !isBlank(q.getExplanation())
                    ? q.getExplanation().trim()
                    : "Review this concept in the lesson to reinforce understanding.";

            validated.add(GeneratedQuestionDto.builder()
                    .question(qText)
                    .option1(o1)
                    .option2(o2)
                    .option3(o3)
                    .option4(o4)
                    .correctAnswer(ans)
                    .explanation(explanation)
                    .questionType(qType)
                    .difficulty(difficulty)
                    .xpReward(xp)
                    .provider(q.getProvider())
                    .fallbackUsed(q.isFallbackUsed())
                    .fallbackReason(q.getFallbackReason())
                    .schemaValidated(q.isSchemaValidated())
                    .build());

            if (validated.size() >= maxCount) {
                break;
            }
        }
        return validated;
    }

    public StoryParseResult parseStoryWithValidation(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new StoryParseResult(null, ValidationResult.fail("Empty AI story response."));
        }
        try {
            String cleanJson = stripMarkdownFences(rawJson);
            String payload = extractJsonPayload(cleanJson);
            if (payload == null || !payload.startsWith("{")) {
                return new StoryParseResult(null, ValidationResult.fail("AI story response must be a JSON object."));
            }

            ValidationResult schemaResult = schemaValidator.validateStoryJson(payload);
            if (!schemaResult.valid()) {
                log.warn("AI story JSON failed formal schema validation: {}", schemaResult.summary());
                return new StoryParseResult(null, schemaResult);
            }

            JsonNode storyNode = objectMapper.readTree(payload);
            ValidationResult safetyResult = schemaValidator.validateStoryNodeSafety(storyNode);
            if (!safetyResult.valid()) {
                log.warn("AI story JSON failed safety validation: {}", safetyResult.summary());
                return new StoryParseResult(null, safetyResult);
            }

            StoryResponseDto story = objectMapper.readValue(payload, StoryResponseDto.class);
            story.setSchemaValidated(true);
            return new StoryParseResult(story, ValidationResult.pass());
        } catch (Exception e) {
            return new StoryParseResult(null, ValidationResult.fail("Malformed story JSON: " + e.getMessage()));
        }
    }

    public StoryResponseDto parseStory(String rawJson) {
        return parseStoryWithValidation(rawJson).story();
    }

    private String resolveMcqAnswer(String ans, List<String> opts) {
        for (String opt : opts) {
            if (opt.equalsIgnoreCase(ans)) {
                return opt;
            }
        }
        String normalized = ans.toUpperCase(Locale.ROOT).replace("OPTION", "").trim();
        return switch (normalized) {
            case "A", "1" -> opts.get(0);
            case "B", "2" -> opts.get(1);
            case "C", "3" -> opts.get(2);
            case "D", "4" -> opts.get(3);
            default -> null;
        };
    }

    private String normalizeDifficulty(String diff) {
        String upper = diff.trim().toUpperCase(Locale.ROOT);
        if ("EASY".equals(upper) || "MEDIUM".equals(upper) || "HARD".equals(upper)) {
            return upper;
        }
        return "MEDIUM";
    }

    private String normalizeQuestionKey(String q) {
        return q.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{L}\\p{N}]+", " ").trim();
    }

    private String stripMarkdownFences(String raw) {
        String clean = raw.trim();
        if (clean.startsWith("```json")) {
            clean = clean.substring(7);
        } else if (clean.startsWith("```")) {
            clean = clean.substring(3);
        }
        if (clean.endsWith("```")) {
            clean = clean.substring(0, clean.length() - 3);
        }
        return clean.trim();
    }

    private String extractJsonPayload(String text) {
        int arrStart = text.indexOf('[');
        int objStart = text.indexOf('{');
        if (arrStart >= 0 && (objStart < 0 || arrStart < objStart)) {
            int arrEnd = text.lastIndexOf(']');
            return arrEnd > arrStart ? text.substring(arrStart, arrEnd + 1) : null;
        }
        if (objStart >= 0) {
            int objEnd = text.lastIndexOf('}');
            return objEnd > objStart ? text.substring(objStart, objEnd + 1) : null;
        }
        return null;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }

    public record QuestionParseResult(List<GeneratedQuestionDto> questions, ValidationResult validation) {}
    public record StoryParseResult(StoryResponseDto story, ValidationResult validation) {}
}
