package org.gamifiedplatform.ai.embedding;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Optional Gemini embedding provider used when {@code gemini.embedding-model} and {@code gemini.api-key} are configured.
 */
@Slf4j
@Component("geminiEmbeddingProvider")
public class GeminiEmbeddingProvider implements EmbeddingProvider {

    private static final String EMBED_ENDPOINT_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:embedContent";

    @Value("${ai.external.enabled:true}")
    private boolean externalAiEnabled = true;

    @Value("${gemini.api-key:}")
    private String apiKey;

    @Value("${gemini.embedding-model:}")
    private String embeddingModel;

    private final RestTemplate restTemplate;

    @Autowired
    public GeminiEmbeddingProvider(RestTemplateBuilder restTemplateBuilder,
                                   @Value("${gemini.timeout-ms:12000}") long timeoutMs) {
        long safeTimeout = Math.max(2000L, timeoutMs);
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(java.time.Duration.ofMillis(Math.min(5000L, safeTimeout)))
                .setReadTimeout(java.time.Duration.ofMillis(safeTimeout))
                .build();
    }

    public GeminiEmbeddingProvider(RestTemplateBuilder restTemplateBuilder) {
        this(restTemplateBuilder, 12000L);
    }

    public String getConfiguredEmbeddingModel() {
        if (embeddingModel == null || embeddingModel.isBlank()) return "";
        String trimmed = embeddingModel.trim();
        return trimmed.startsWith("models/") ? trimmed.substring("models/".length()) : trimmed;
    }

    @Override
    public String getProviderName() {
        return "GoogleGeminiEmbedding";
    }

    @Override
    public boolean isSemanticEmbeddingModel() {
        return true;
    }

    @Override
    public boolean isAvailable() {
        return externalAiEnabled
                && apiKey != null && !apiKey.trim().isEmpty()
                && !apiKey.startsWith("YOUR_")
                && !"your_api_key".equalsIgnoreCase(apiKey.trim())
                && embeddingModel != null && !embeddingModel.trim().isEmpty();
    }

    @Override
    @SuppressWarnings("unchecked")
    public double[] embed(String text) {
        if (!isAvailable() || text == null || text.trim().isEmpty()) {
            return null;
        }

        String modelName = embeddingModel.trim();
        if (modelName.startsWith("models/")) {
            modelName = modelName.substring("models/".length());
        }

        String url = String.format(EMBED_ENDPOINT_TEMPLATE, modelName);
        Map<String, Object> body = Map.of(
                "content", Map.of("parts", List.of(Map.of("text", text)))
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey.trim());
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                log.warn("Gemini embedding request returned status {} for model '{}'.", response.getStatusCode().value(), modelName);
                return null;
            }
            Object embeddingObj = response.getBody().get("embedding");
            if (!(embeddingObj instanceof Map<?, ?> embeddingMap)) {
                return null;
            }
            Object valuesObj = embeddingMap.get("values");
            if (!(valuesObj instanceof List<?> values) || values.isEmpty()) {
                return null;
            }
            double[] result = new double[values.size()];
            for (int i = 0; i < values.size(); i++) {
                result[i] = ((Number) values.get(i)).doubleValue();
            }
            return result;
        } catch (HttpStatusCodeException e) {
            log.warn("Gemini embedding failed for model '{}' with HTTP status {}. Falling back to local vectorizer.",
                    modelName, e.getStatusCode().value());
            return null;
        } catch (RestClientException e) {
            log.warn("Gemini embedding client error ({}). Falling back to local vectorizer.", e.getClass().getSimpleName());
            return null;
        }
    }
}
