package org.gamifiedplatform.ai.embedding;

/**
 * Abstraction for text embedding providers used in lesson passage retrieval.
 */
public interface EmbeddingProvider {

    String getProviderName();

    /**
     * @return {@code true} only when backed by a neural semantic embedding model;
     *         {@code false} for lexical/n-gram vectorization.
     */
    boolean isSemanticEmbeddingModel();

    boolean isAvailable();

    double[] embed(String text);
}
