package org.gamifiedplatform.ai.parser;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.gamifiedplatform.dto.GeneratedQuestionDto;
import org.gamifiedplatform.dto.StoryResponseDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ResponseParser {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<GeneratedQuestionDto> parseQuestions(String rawJson) {
        List<GeneratedQuestionDto> list = new ArrayList<>();
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return list;
        }

        try {
            // Strip markdown backticks if returned as ```json ... ```
            String cleanJson = rawJson.trim();
            if (cleanJson.startsWith("```json")) {
                cleanJson = cleanJson.substring(7);
            } else if (cleanJson.startsWith("```")) {
                cleanJson = cleanJson.substring(3);
            }
            if (cleanJson.endsWith("```")) {
                cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
            }
            cleanJson = cleanJson.trim();

            if (cleanJson.startsWith("[")) {
                return objectMapper.readValue(cleanJson, new TypeReference<List<GeneratedQuestionDto>>() {});
            } else if (cleanJson.startsWith("{")) {
                JsonNode node = objectMapper.readTree(cleanJson);
                if (node.has("questions") && node.get("questions").isArray()) {
                    return objectMapper.readValue(node.get("questions").toString(), new TypeReference<List<GeneratedQuestionDto>>() {});
                }
            }
        } catch (Exception e) {
            // Fallback parsing or return partial
        }
        return list;
    }

    public StoryResponseDto parseStory(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) return null;
        try {
            String cleanJson = rawJson.trim();
            if (cleanJson.startsWith("```json")) cleanJson = cleanJson.substring(7);
            else if (cleanJson.startsWith("```")) cleanJson = cleanJson.substring(3);
            if (cleanJson.endsWith("```")) cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
            cleanJson = cleanJson.trim();

            return objectMapper.readValue(cleanJson, StoryResponseDto.class);
        } catch (Exception e) {
            return null;
        }
    }
}
