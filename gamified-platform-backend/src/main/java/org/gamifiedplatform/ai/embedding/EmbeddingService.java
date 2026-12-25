package org.gamifiedplatform.ai.embedding;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates embedding generation, per-lesson passage embedding caching,
 * cache invalidation when lesson content changes, and cosine similarity calculation.
 */
@Slf4j
@Service
public class EmbeddingService {

    private final GeminiEmbeddingProvider geminiEmbeddingProvider;
    private final HashingTfIdfEmbeddingProvider localEmbeddingProvider;

    private final Map<Long, CachedLessonPassages> lessonCache = new ConcurrentHashMap<>();

    public EmbeddingService(GeminiEmbeddingProvider geminiEmbeddingProvider,
                            HashingTfIdfEmbeddingProvider localEmbeddingProvider) {
        this.geminiEmbeddingProvider = geminiEmbeddingProvider;
        this.localEmbeddingProvider = localEmbeddingProvider;
    }

    public EmbeddingSelection getActiveProviderInfo() {
        if (geminiEmbeddingProvider.isAvailable()) {
            return new EmbeddingSelection(geminiEmbeddingProvider.getProviderName(), true);
        }
        return new EmbeddingSelection(localEmbeddingProvider.getProviderName(), false);
    }

    /**
     * Returns cached passage embeddings for a lesson, refreshing automatically when contentHash changes.
     */
    public List<EmbeddedPassage> getOrComputeLessonPassages(Long lessonId, String contentFingerprint, List<PassageInput> passages) {
        String hash = sha256(contentFingerprint != null ? contentFingerprint : "");
        if (lessonId != null) {
            CachedLessonPassages cached = lessonCache.get(lessonId);
            if (cached != null && cached.contentHash().equals(hash)) {
                return cached.embeddedPassages();
            }
        }

        List<EmbeddedPassage> computed = new ArrayList<>(passages.size());
        String providerUsed = localEmbeddingProvider.getProviderName();
        boolean semanticUsed = false;

        // Embed all passages atomically with one provider so vector dimensions & spaces are always compatible.
        boolean useGemini = geminiEmbeddingProvider.isAvailable();
        if (useGemini) {
            List<EmbeddedPassage> geminiPassages = new ArrayList<>(passages.size());
            boolean allSucceeded = true;
            for (PassageInput p : passages) {
                double[] vec = geminiEmbeddingProvider.embed(p.text());
                if (vec == null || vec.length == 0) {
                    allSucceeded = false;
                    break;
                }
                geminiPassages.add(new EmbeddedPassage(
                        p.source(), p.text(), vec, geminiEmbeddingProvider.getProviderName(), true));
            }
            if (allSucceeded && !geminiPassages.isEmpty()) {
                int dim = geminiPassages.get(0).vector().length;
                boolean uniformDims = geminiPassages.stream().allMatch(ep -> ep.vector().length == dim);
                if (uniformDims) {
                    computed = geminiPassages;
                    providerUsed = geminiEmbeddingProvider.getProviderName();
                    semanticUsed = true;
                } else {
                    log.warn("Gemini returned inconsistent embedding dimensions for lesson {}. Falling back to {} for all passages.",
                            lessonId, localEmbeddingProvider.getProviderName());
                }
            } else {
                log.warn("Gemini embedding failed mid-batch for lesson {}. Falling back to {} for all passages to prevent vector mismatch.",
                        lessonId, localEmbeddingProvider.getProviderName());
            }
        }

        if (computed.isEmpty()) {
            for (PassageInput p : passages) {
                double[] vec = localEmbeddingProvider.embed(p.text());
                computed.add(new EmbeddedPassage(
                        p.source(), p.text(), vec, localEmbeddingProvider.getProviderName(), localEmbeddingProvider.isSemanticEmbeddingModel()));
            }
            providerUsed = localEmbeddingProvider.getProviderName();
            semanticUsed = localEmbeddingProvider.isSemanticEmbeddingModel();
        }

        if (lessonId != null) {
            lessonCache.put(lessonId, new CachedLessonPassages(hash, computed));
            log.debug("Cached {} passage embeddings for lesson {} using {} (semantic={}).",
                    computed.size(), lessonId, providerUsed, semanticUsed);
        }

        return computed;
    }

    public EmbeddingResult embedQuery(String queryText) {
        return embedWithProvider(queryText);
    }

    public EmbeddingResult embedQueryLocal(String queryText) {
        return new EmbeddingResult(
                localEmbeddingProvider.embed(queryText),
                localEmbeddingProvider.getProviderName(),
                localEmbeddingProvider.isSemanticEmbeddingModel()
        );
    }

    public void evictLessonCache(Long lessonId) {
        if (lessonId != null) {
            lessonCache.remove(lessonId);
        }
    }

    public void clearCache() {
        lessonCache.clear();
    }

    public double cosineSimilarity(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA <= 0.0 || normB <= 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private EmbeddingResult embedWithProvider(String text) {
        if (geminiEmbeddingProvider.isAvailable()) {
            double[] vec = geminiEmbeddingProvider.embed(text);
            if (vec != null && vec.length > 0) {
                return new EmbeddingResult(vec, geminiEmbeddingProvider.getProviderName(), true);
            }
        }
        return new EmbeddingResult(
                localEmbeddingProvider.embed(text),
                localEmbeddingProvider.getProviderName(),
                localEmbeddingProvider.isSemanticEmbeddingModel()
        );
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }

    public record PassageInput(String source, String text) {}

    public record EmbeddedPassage(String source, String text, double[] vector, String providerName, boolean semantic) {}

    public record EmbeddingResult(double[] vector, String providerName, boolean semantic) {}

    public record EmbeddingSelection(String providerName, boolean semantic) {}

    private record CachedLessonPassages(String contentHash, List<EmbeddedPassage> embeddedPassages) {}
}
