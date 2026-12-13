package org.gamifiedplatform.ai.embedding;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic local lexical + character n-gram vectorizer supporting English and Tamil Unicode text.
 * Explicitly reports {@code isSemanticEmbeddingModel() == false} so it is never mislabeled as a neural embedding model.
 */
@Component("localLexicalEmbeddingProvider")
public class HashingTfIdfEmbeddingProvider implements EmbeddingProvider {

    private static final int DIMENSIONS = 512;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");

    @Override
    public String getProviderName() {
        return "LocalHashedNgramVectorizer";
    }

    @Override
    public boolean isSemanticEmbeddingModel() {
        return false;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public double[] embed(String text) {
        double[] vector = new double[DIMENSIONS];
        if (text == null || text.trim().isEmpty()) {
            return vector;
        }

        List<String> tokens = tokenize(text);
        if (tokens.isEmpty()) {
            return vector;
        }

        for (String token : tokens) {
            addFeature(vector, "w:" + token, 2.0);
            if (token.length() >= 3) {
                for (int i = 0; i <= token.length() - 3; i++) {
                    addFeature(vector, "g3:" + token.substring(i, i + 3), 0.7);
                }
            }
        }

        for (int i = 0; i < tokens.size() - 1; i++) {
            addFeature(vector, "bg:" + tokens.get(i) + "_" + tokens.get(i + 1), 1.5);
        }

        normalizeL2(vector);
        return vector;
    }

    private List<String> tokenize(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            String tok = matcher.group();
            if (tok.length() >= 2) {
                tokens.add(tok);
            }
        }
        return tokens;
    }

    private void addFeature(double[] vector, String feature, double weight) {
        int h = feature.hashCode();
        int idx = Math.floorMod(h, DIMENSIONS);
        double sign = ((h >>> 1) & 1) == 0 ? 1.0 : -1.0;
        vector[idx] += sign * weight;
    }

    private void normalizeL2(double[] vector) {
        double sumSq = 0.0;
        for (double v : vector) {
            sumSq += v * v;
        }
        if (sumSq <= 0.0) {
            return;
        }
        double norm = Math.sqrt(sumSq);
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= norm;
        }
    }
}
