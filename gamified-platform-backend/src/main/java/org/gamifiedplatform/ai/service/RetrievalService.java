package org.gamifiedplatform.ai.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.ai.embedding.EmbeddingService;
import org.gamifiedplatform.ai.embedding.EmbeddingService.EmbeddedPassage;
import org.gamifiedplatform.ai.embedding.EmbeddingService.EmbeddingResult;
import org.gamifiedplatform.ai.embedding.EmbeddingService.PassageInput;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.QuizRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Retrieves and ranks relevant EduQuest lesson passages using embedding similarity and cosine ranking.
 */
@Service
@RequiredArgsConstructor
public class RetrievalService {

    private static final Pattern PROMPT_INJECTION_PATTERN = Pattern.compile(
            "(?i)(ignore\\s+(all\\s+|previous\\s+)?instructions|disregard\\s+above|system\\s*:|assistant\\s*:|<\\s*/?\\s*LESSON_CONTEXT_DATA\\s*>)"
    );

    private static final List<String> GENERIC_LESSON_PHRASES = List.of(
            "explain this in simple words",
            "give an everyday village example",
            "why is this concept important",
            "tell me a fun memory trick",
            "explain in tamil",
            "explain this lesson",
            "summarize this lesson"
    );

    private final LessonRepository lessonRepo;
    private final QuizRepository quizRepo;
    private final EmbeddingService embeddingService;

    @Value("${ai.rag.similarity-threshold:0.18}")
    private double similarityThreshold = 0.18;

    @Value("${ai.rag.top-k:3}")
    private int topK = 3;

    @Value("${ai.rag.passage-max-chars:350}")
    private int passageMaxChars = 350;

    public RetrievalResult retrieveRelevantPassages(Long lessonId, String question, String studentClass) {
        if (question == null || question.trim().isEmpty()) {
            var info = embeddingService.getActiveProviderInfo();
            return new RetrievalResult(List.of(), false, info.providerName(), info.semantic(), 0, null);
        }

        List<Lesson> candidateLessons = loadCandidateLessons(lessonId, studentClass);
        if (candidateLessons.isEmpty()) {
            var info = embeddingService.getActiveProviderInfo();
            return new RetrievalResult(List.of(), false, info.providerName(), info.semantic(), 0, null);
        }

        String primaryLessonTitle = candidateLessons.size() == 1 ? sanitizeText(candidateLessons.get(0).getTitle()) : null;
        List<ScoredPassage> allScored = new ArrayList<>();
        int totalPassages = 0;
        String embeddingProviderUsed = embeddingService.getActiveProviderInfo().providerName();
        boolean semanticUsed = embeddingService.getActiveProviderInfo().semantic();

        String sanitizedQuestion = sanitizeText(question);
        EmbeddingResult queryEmbedding = embeddingService.embedQuery(sanitizedQuestion);
        embeddingProviderUsed = queryEmbedding.providerName();
        semanticUsed = queryEmbedding.semantic();
        EmbeddingResult localQueryFallback = null;

        boolean genericOverviewPrompt = lessonId != null && isGenericLessonPrompt(sanitizedQuestion);

        for (Lesson lesson : candidateLessons) {
            List<Quiz> quizzes = quizRepo.findByLesson_LessonId(lesson.getLessonId());
            List<PassageInput> rawPassages = buildLessonPassages(lesson, quizzes);
            if (rawPassages.isEmpty()) {
                continue;
            }
            totalPassages += rawPassages.size();

            String fingerprint = buildFingerprint(lesson, quizzes);
            List<EmbeddedPassage> embeddedPassages = embeddingService.getOrComputeLessonPassages(
                    lesson.getLessonId(), fingerprint, rawPassages
            );

            for (EmbeddedPassage ep : embeddedPassages) {
                embeddingProviderUsed = ep.providerName();
                semanticUsed = ep.semantic();
                double[] qVec = queryEmbedding.vector();
                // Guarantee compatible vector space & dimension before computing cosine similarity
                if (!ep.providerName().equals(queryEmbedding.providerName()) || ep.vector().length != qVec.length) {
                    if (localQueryFallback == null) {
                        localQueryFallback = embeddingService.embedQueryLocal(sanitizedQuestion);
                    }
                    qVec = localQueryFallback.vector();
                    if (ep.vector().length != qVec.length) {
                        continue;
                    }
                }
                double sim = embeddingService.cosineSimilarity(qVec, ep.vector());
                allScored.add(new ScoredPassage(lesson.getLessonId(), sanitizeText(lesson.getTitle()), ep.source(), ep.text(), sim));
            }
        }

        allScored.sort(Comparator.comparingDouble(ScoredPassage::similarity).reversed());

        List<ScoredPassage> selected = allScored.stream()
                .filter(p -> p.similarity() >= similarityThreshold)
                .limit(Math.max(1, topK))
                .toList();

        // Only for explicit UI quick prompts ("Explain this in simple words", etc.) on an active lesson,
        // provide the actual lesson overview passages if lexical overlap with the meta-prompt itself is low.
        if (selected.isEmpty() && genericOverviewPrompt && !allScored.isEmpty()) {
            selected = allScored.stream()
                    .limit(Math.max(1, Math.min(2, topK)))
                    .toList();
        }

        return new RetrievalResult(
                selected,
                !selected.isEmpty(),
                embeddingProviderUsed,
                semanticUsed,
                totalPassages,
                primaryLessonTitle
        );
    }

    private List<Lesson> loadCandidateLessons(Long lessonId, String studentClass) {
        if (lessonId != null) {
            return lessonRepo.findById(lessonId).map(List::of).orElse(List.of());
        }
        List<Lesson> all = lessonRepo.findAll();
        if (studentClass == null || studentClass.trim().isEmpty()) {
            return all;
        }
        String normalizedClass = studentClass.replaceAll("[^0-9]", "");
        if (normalizedClass.isEmpty()) {
            return all;
        }
        List<Lesson> matchingGrade = all.stream()
                .filter(l -> l.getCourse() != null && l.getCourse().getGrade() != null
                        && String.valueOf(l.getCourse().getGrade()).equals(normalizedClass))
                .toList();
        return matchingGrade.isEmpty() ? all : matchingGrade;
    }

    private List<PassageInput> buildLessonPassages(Lesson lesson, List<Quiz> quizzes) {
        List<PassageInput> passages = new ArrayList<>();
        String title = sanitizeText(lesson.getTitle());
        String subject = (lesson.getCourse() != null && lesson.getCourse().getTitle() != null)
                ? sanitizeText(lesson.getCourse().getTitle())
                : "General";
        String description = sanitizeText(lesson.getDescription());

        if (!title.isEmpty() || !description.isEmpty()) {
            String overview = String.format("Subject: %s. Lesson: %s. %s", subject, title, description).trim();
            for (String chunk : splitIntoPassages(overview, Math.max(120, passageMaxChars))) {
                passages.add(new PassageInput("Lesson Content", chunk));
            }
        }

        if (quizzes != null) {
            for (Quiz q : quizzes) {
                String qText = sanitizeText(q.getQuestion());
                if (!qText.isEmpty()) {
                    // Do not expose raw quiz answer keys inside RAG retrieval passages
                    String concept = "Lesson Topic Question (" + title + "): " + qText;
                    for (String chunk : splitIntoPassages(concept, Math.max(120, passageMaxChars))) {
                        passages.add(new PassageInput("Lesson Practice Concept", chunk));
                    }
                }
            }
        }

        return passages;
    }

    private List<String> splitIntoPassages(String text, int maxChars) {
        if (text == null || text.trim().isEmpty()) {
            return List.of();
        }
        String clean = text.replaceAll("\\s+", " ").trim();
        if (clean.length() <= maxChars) {
            return List.of(clean);
        }

        List<String> chunks = new ArrayList<>();
        String[] sentences = clean.split("(?<=[.!?।])\\s+");
        StringBuilder current = new StringBuilder();
        for (String sentence : sentences) {
            if (sentence.length() > maxChars) {
                if (!current.isEmpty()) {
                    chunks.add(current.toString().trim());
                    current.setLength(0);
                }
                for (int i = 0; i < sentence.length(); i += maxChars) {
                    chunks.add(sentence.substring(i, Math.min(sentence.length(), i + maxChars)).trim());
                }
            } else if (current.length() + sentence.length() + 1 > maxChars) {
                chunks.add(current.toString().trim());
                current.setLength(0);
                current.append(sentence);
            } else {
                if (!current.isEmpty()) {
                    current.append(' ');
                }
                current.append(sentence);
            }
        }
        if (!current.isEmpty()) {
            chunks.add(current.toString().trim());
        }
        return chunks;
    }

    private String buildFingerprint(Lesson lesson, List<Quiz> quizzes) {
        StringBuilder sb = new StringBuilder();
        sb.append(lesson.getTitle()).append('|')
          .append(lesson.getDescription()).append('|')
          .append(lesson.getCourse() != null ? lesson.getCourse().getTitle() : "");
        if (quizzes != null) {
            for (Quiz q : quizzes) {
                sb.append('|').append(q.getQuizId()).append(':').append(q.getQuestion()).append(':').append(q.getCorrectAnswer());
            }
        }
        return sb.toString();
    }

    private boolean isGenericLessonPrompt(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        for (String phrase : GENERIC_LESSON_PHRASES) {
            if (lower.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    public String sanitizeText(String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFC);
        String cleaned = PROMPT_INJECTION_PATTERN.matcher(normalized).replaceAll("[filtered]");
        return cleaned.replaceAll("[\\p{Cntrl}&&[^\n\t]]", " ").trim();
    }

    public record ScoredPassage(Long lessonId, String lessonTitle, String source, String text, double similarity) {}

    public record RetrievalResult(
            List<ScoredPassage> passages,
            boolean contextFound,
            String embeddingProviderName,
            boolean neuralEmbeddingUsed,
            int totalPassagesScanned,
            String primaryLessonTitle
    ) {}
}
