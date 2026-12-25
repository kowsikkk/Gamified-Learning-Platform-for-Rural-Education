package org.gamifiedplatform.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Formal Draft-07 JSON Schema validator plus application-level semantic & safety validation
 * for AI-generated quiz questions and educational story responses.
 * Loads canonical schema definitions from {@code classpath:schemas/*.schema.json}.
 */
@Slf4j
@Component
public class JsonSchemaValidator {

    private static final Pattern UNSAFE_CONTENT_PATTERN = Pattern.compile(
            "(?i)(<\\s*script|</\\s*script|javascript\\s*:|on(error|load|click|mouseover)\\s*=|<\\s*iframe|<\\s*object|<\\s*embed)"
    );

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JsonNode quizSchema;
    private final JsonNode storySchema;

    public JsonSchemaValidator() {
        this.quizSchema = loadSchema("schemas/quiz-questions.schema.json");
        this.storySchema = loadSchema("schemas/story-response.schema.json");
    }

    public ValidationResult validateQuizJson(String json) {
        return validateAgainstSchema(json, quizSchema);
    }

    public ValidationResult validateStoryJson(String json) {
        return validateAgainstSchema(json, storySchema);
    }

    public ValidationResult validateAgainstSchema(String rawJson, JsonNode schema) {
        if (rawJson == null || rawJson.isBlank()) {
            return ValidationResult.fail("JSON payload is empty.");
        }
        if (schema == null) {
            return ValidationResult.fail("JSON schema definition could not be loaded.");
        }
        JsonNode instance;
        try {
            instance = objectMapper.readTree(rawJson);
        } catch (Exception e) {
            return ValidationResult.fail("Malformed JSON syntax: " + e.getMessage());
        }
        List<String> errors = new ArrayList<>();
        validateNode(instance, schema, "$", errors);
        return errors.isEmpty() ? ValidationResult.pass() : new ValidationResult(false, errors);
    }

    public ValidationResult validateQuizNodeSafetyAndSemantics(JsonNode arrayNode) {
        List<String> errors = new ArrayList<>();
        if (arrayNode == null || !arrayNode.isArray()) {
            return ValidationResult.fail("Quiz payload must be a JSON array.");
        }
        Set<String> seenQuestions = new HashSet<>();
        for (int i = 0; i < arrayNode.size(); i++) {
            JsonNode item = arrayNode.get(i);
            String path = "$[" + i + "]";
            if (item == null || !item.isObject()) {
                errors.add(path + ": item must be an object");
                continue;
            }
            String qText = item.path("question").asText("").trim();
            String qType = item.path("questionType").asText("MCQ").trim().toUpperCase(Locale.ROOT);
            String o1 = item.path("option1").asText("").trim();
            String o2 = item.path("option2").asText("").trim();
            String o3 = item.path("option3").asText("").trim();
            String o4 = item.path("option4").asText("").trim();
            String ans = item.path("correctAnswer").asText("").trim();
            String explanation = item.path("explanation").asText("").trim();

            if (containsUnsafeContent(qText) || containsUnsafeContent(o1) || containsUnsafeContent(o2)
                    || containsUnsafeContent(o3) || containsUnsafeContent(o4)
                    || containsUnsafeContent(ans) || containsUnsafeContent(explanation)) {
                errors.add(path + ": unsafe HTML/script content detected");
            }

            String qKey = qText.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{L}\\p{N}]+", " ").trim();
            if (!seenQuestions.add(qKey)) {
                errors.add(path + ": duplicate question text detected");
            }

            if ("TRUE_FALSE".equals(qType)) {
                if (!ans.equalsIgnoreCase("True") && !ans.equalsIgnoreCase("False")
                        && !ans.equalsIgnoreCase("T") && !ans.equalsIgnoreCase("F")) {
                    errors.add(path + ".correctAnswer: TRUE_FALSE answer must be True or False");
                }
            } else if ("MCQ".equals(qType)) {
                if (o1.isEmpty() || o2.isEmpty() || o3.isEmpty() || o4.isEmpty()) {
                    errors.add(path + ": MCQ requires 4 non-empty options (option1..option4)");
                } else {
                    List<String> opts = List.of(o1, o2, o3, o4);
                    Set<String> distinct = new HashSet<>();
                    opts.forEach(o -> distinct.add(o.toLowerCase(Locale.ROOT)));
                    if (distinct.size() < 4) {
                        errors.add(path + ": MCQ options must all be distinct");
                    }
                    boolean matches = opts.stream().anyMatch(o -> o.equalsIgnoreCase(ans))
                            || Set.of("A", "B", "C", "D", "1", "2", "3", "4", "OPTIONA", "OPTIONB", "OPTIONC", "OPTIOND",
                                      "OPTION1", "OPTION2", "OPTION3", "OPTION4")
                                  .contains(ans.toUpperCase(Locale.ROOT).replaceAll("\\s+", ""));
                    if (!matches) {
                        errors.add(path + ".correctAnswer: must match one of option1..option4");
                    }
                }
            }
        }
        return errors.isEmpty() ? ValidationResult.pass() : new ValidationResult(false, errors);
    }

    public ValidationResult validateStoryNodeSafety(JsonNode storyNode) {
        List<String> errors = new ArrayList<>();
        if (storyNode == null || !storyNode.isObject()) {
            return ValidationResult.fail("Story payload must be a JSON object.");
        }
        for (String field : List.of("title", "storyText", "learningObjective", "moral", "summary")) {
            String val = storyNode.path(field).asText("");
            if (containsUnsafeContent(val)) {
                errors.add("$." + field + ": unsafe HTML/script content detected");
            }
        }
        for (String arrField : List.of("characters", "examples")) {
            JsonNode arr = storyNode.path(arrField);
            if (arr.isArray()) {
                for (int i = 0; i < arr.size(); i++) {
                    if (containsUnsafeContent(arr.get(i).asText(""))) {
                        errors.add("$." + arrField + "[" + i + "]: unsafe HTML/script content detected");
                    }
                }
            }
        }
        return errors.isEmpty() ? ValidationResult.pass() : new ValidationResult(false, errors);
    }

    public boolean containsUnsafeContent(String value) {
        return value != null && UNSAFE_CONTENT_PATTERN.matcher(value).find();
    }

    private void validateNode(JsonNode node, JsonNode schema, String path, List<String> errors) {
        if (schema.has("type")) {
            String expectedType = schema.get("type").asText();
            if (!matchesType(node, expectedType)) {
                errors.add(path + ": expected type '" + expectedType + "' but got '" + actualType(node) + "'");
                return;
            }
        }

        if (schema.has("enum") && schema.get("enum").isArray()) {
            boolean found = false;
            for (JsonNode allowed : schema.get("enum")) {
                if (allowed.equals(node)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                errors.add(path + ": value " + node + " is not in allowed enum " + schema.get("enum"));
            }
        }

        if (node.isTextual()) {
            String text = node.asText();
            if (schema.has("minLength") && text.length() < schema.get("minLength").asInt()) {
                errors.add(path + ": length " + text.length() + " is shorter than minLength " + schema.get("minLength").asInt());
            }
            if (schema.has("maxLength") && text.length() > schema.get("maxLength").asInt()) {
                errors.add(path + ": length " + text.length() + " exceeds maxLength " + schema.get("maxLength").asInt());
            }
            if (schema.has("pattern") && !Pattern.compile(schema.get("pattern").asText()).matcher(text).matches()) {
                errors.add(path + ": does not match required pattern");
            }
        }

        if (node.isNumber()) {
            double val = node.asDouble();
            if (schema.has("minimum") && val < schema.get("minimum").asDouble()) {
                errors.add(path + ": value " + val + " is less than minimum " + schema.get("minimum").asDouble());
            }
            if (schema.has("maximum") && val > schema.get("maximum").asDouble()) {
                errors.add(path + ": value " + val + " exceeds maximum " + schema.get("maximum").asDouble());
            }
        }

        if (node.isArray()) {
            if (schema.has("minItems") && node.size() < schema.get("minItems").asInt()) {
                errors.add(path + ": array size " + node.size() + " is less than minItems " + schema.get("minItems").asInt());
            }
            if (schema.has("maxItems") && node.size() > schema.get("maxItems").asInt()) {
                errors.add(path + ": array size " + node.size() + " exceeds maxItems " + schema.get("maxItems").asInt());
            }
            if (schema.has("items") && schema.get("items").isObject()) {
                JsonNode itemSchema = schema.get("items");
                for (int i = 0; i < node.size(); i++) {
                    validateNode(node.get(i), itemSchema, path + "[" + i + "]", errors);
                }
            }
        }

        if (node.isObject()) {
            if (schema.has("required") && schema.get("required").isArray()) {
                for (JsonNode req : schema.get("required")) {
                    String field = req.asText();
                    if (!node.has(field) || node.get(field).isNull()) {
                        errors.add(path + ": missing required property '" + field + "'");
                    }
                }
            }
            JsonNode props = schema.path("properties");
            boolean allowAdditional = !schema.has("additionalProperties") || schema.get("additionalProperties").asBoolean(true);
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String fieldName = entry.getKey();
                if (props.has(fieldName)) {
                    validateNode(entry.getValue(), props.get(fieldName), path + "." + fieldName, errors);
                } else if (!allowAdditional) {
                    errors.add(path + ": unexpected additional property '" + fieldName + "'");
                }
            }
        }
    }

    private boolean matchesType(JsonNode node, String expected) {
        return switch (expected) {
            case "object" -> node.isObject();
            case "array" -> node.isArray();
            case "string" -> node.isTextual();
            case "integer" -> node.isIntegralNumber();
            case "number" -> node.isNumber();
            case "boolean" -> node.isBoolean();
            case "null" -> node.isNull();
            default -> false;
        };
    }

    private String actualType(JsonNode node) {
        if (node == null || node.isNull()) return "null";
        if (node.isObject()) return "object";
        if (node.isArray()) return "array";
        if (node.isTextual()) return "string";
        if (node.isIntegralNumber()) return "integer";
        if (node.isNumber()) return "number";
        if (node.isBoolean()) return "boolean";
        return node.getNodeType().name().toLowerCase(Locale.ROOT);
    }

    private JsonNode loadSchema(String classpathLocation) {
        try (InputStream is = new ClassPathResource(classpathLocation).getInputStream()) {
            return objectMapper.readTree(is);
        } catch (Exception e) {
            log.error("Failed to load JSON schema from {}: {}", classpathLocation, e.getMessage());
            return null;
        }
    }

    public record ValidationResult(boolean valid, List<String> errors) {
        public static ValidationResult pass() {
            return new ValidationResult(true, List.of());
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, List.of(message));
        }

        public String summary() {
            return valid ? "VALID" : String.join("; ", errors.subList(0, Math.min(errors.size(), 5)));
        }
    }
}
