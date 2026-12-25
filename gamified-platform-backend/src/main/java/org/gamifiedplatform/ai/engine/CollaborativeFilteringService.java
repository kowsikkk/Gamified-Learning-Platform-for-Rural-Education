package org.gamifiedplatform.ai.engine;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.GameHistoryRepository;
import org.gamifiedplatform.repository.ProgressRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Privacy-preserving user-based Collaborative Filtering service.
 *
 * 1. Constructs a sparse student-lesson interaction matrix from real DB Progress & GameHistory rows:
 *      interaction(u, l) = 0.40 * completion + 0.45 * normalizedScore + 0.15 * engagementFactor
 * 2. Computes cosine similarity between target student and peer interaction vectors.
 * 3. Selects top-K similar students (similarity >= minSimilarity).
 * 4. Predicts normalized relevance scores in [0, 100] for unfinished, eligible lessons.
 *
 * Privacy guarantee: never exposes peer names, IDs, emails, or individual scores to callers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollaborativeFilteringService {

    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;

    @Value("${collab.top-k:5}")
    private int topK = 5;

    @Value("${collab.min-similarity:0.10}")
    private double minSimilarity = 0.10;

    public Map<Long, CollaborativePrediction> predictLessonRelevance(Student targetStudent,
                                                                     Set<Long> completedLessonIds,
                                                                     Set<Long> eligibleLessonIds) {
        if (targetStudent == null || targetStudent.getStudentId() == null) {
            return Map.of();
        }
        List<Progress> allProgress = progressRepo.findAll();
        List<GameHistory> allGames = gameHistoryRepo.findAll();
        return predictFromRecords(
                targetStudent.getStudentId(),
                completedLessonIds != null ? completedLessonIds : Set.of(),
                eligibleLessonIds != null ? eligibleLessonIds : Set.of(),
                allProgress,
                allGames
        );
    }

    /**
     * Pure computation entry point (also directly unit-testable with synthetic labeled datasets).
     */
    public Map<Long, CollaborativePrediction> predictFromRecords(Long targetStudentId,
                                                                 Set<Long> completedLessonIds,
                                                                 Set<Long> eligibleLessonIds,
                                                                 List<Progress> allProgress,
                                                                 List<GameHistory> allGames) {
        Map<Long, Map<Long, Double>> matrix = buildInteractionMatrix(allProgress, allGames);
        Map<Long, Double> targetVec = matrix.get(targetStudentId);

        // Cold-start student: no interaction history yet
        if (targetVec == null || targetVec.isEmpty()) {
            return Map.of();
        }

        // Compute cosine similarity with every peer who shares at least one lesson
        List<PeerSimilarity> peers = new ArrayList<>();
        for (Map.Entry<Long, Map<Long, Double>> entry : matrix.entrySet()) {
            Long peerId = entry.getKey();
            if (Objects.equals(peerId, targetStudentId)) continue;
            double sim = cosineSimilarity(targetVec, entry.getValue());
            if (sim >= minSimilarity) {
                peers.add(new PeerSimilarity(peerId, sim));
            }
        }

        if (peers.isEmpty()) {
            return Map.of();
        }

        peers.sort(Comparator.comparingDouble(PeerSimilarity::similarity).reversed());
        List<PeerSimilarity> neighbors = peers.subList(0, Math.min(Math.max(1, topK), peers.size()));

        // Predict relevance for unfinished eligible lessons
        Map<Long, Double> weightedSum = new HashMap<>();
        Map<Long, Double> simSum = new HashMap<>();
        Map<Long, Integer> peerCounts = new HashMap<>();

        for (PeerSimilarity neighbor : neighbors) {
            Map<Long, Double> peerVec = matrix.get(neighbor.studentId());
            if (peerVec == null) continue;
            for (Map.Entry<Long, Double> item : peerVec.entrySet()) {
                Long lessonId = item.getKey();
                if (completedLessonIds.contains(lessonId)) continue;
                if (!eligibleLessonIds.isEmpty() && !eligibleLessonIds.contains(lessonId)) continue;
                weightedSum.merge(lessonId, neighbor.similarity() * item.getValue(), Double::sum);
                simSum.merge(lessonId, neighbor.similarity(), Double::sum);
                peerCounts.merge(lessonId, 1, Integer::sum);
            }
        }

        Map<Long, CollaborativePrediction> predictions = new LinkedHashMap<>();
        for (Map.Entry<Long, Double> entry : weightedSum.entrySet()) {
            Long lessonId = entry.getKey();
            double denom = simSum.getOrDefault(lessonId, 0.0);
            if (denom <= 0.0) continue;
            double predicted01 = clamp01(entry.getValue() / denom);
            double score100 = Math.round(predicted01 * 1000.0) / 10.0;
            int count = peerCounts.getOrDefault(lessonId, 0);
            predictions.put(lessonId, new CollaborativePrediction(lessonId, score100, count));
        }

        return predictions;
    }

    public Map<Long, Map<Long, Double>> buildInteractionMatrix(List<Progress> allProgress, List<GameHistory> allGames) {
        Map<Long, Map<Long, Integer>> completionMap = new HashMap<>();
        Map<Long, Map<Long, Double>> scoreMap = new HashMap<>();
        Map<Long, Map<Long, Integer>> playCountMap = new HashMap<>();

        if (allProgress != null) {
            for (Progress p : allProgress) {
                if (p == null || p.getStudent() == null || p.getStudent().getStudentId() == null
                        || p.getLesson() == null || p.getLesson().getLessonId() == null) {
                    continue;
                }
                Long sid = p.getStudent().getStudentId();
                Long lid = p.getLesson().getLessonId();
                if ("COMPLETED".equalsIgnoreCase(p.getStatus())) {
                    completionMap.computeIfAbsent(sid, k -> new HashMap<>()).put(lid, 1);
                }
                Integer best = p.getBestScore() != null ? p.getBestScore() : p.getScore();
                if (best != null) {
                    double norm = clamp01(best / 100.0);
                    scoreMap.computeIfAbsent(sid, k -> new HashMap<>())
                            .merge(lid, norm, Math::max);
                }
                playCountMap.computeIfAbsent(sid, k -> new HashMap<>()).merge(lid, 1, Integer::sum);
            }
        }

        if (allGames != null) {
            for (GameHistory gh : allGames) {
                if (gh == null || gh.getStudent() == null || gh.getStudent().getStudentId() == null
                        || gh.getLesson() == null || gh.getLesson().getLessonId() == null) {
                    continue;
                }
                Long sid = gh.getStudent().getStudentId();
                Long lid = gh.getLesson().getLessonId();
                if (gh.getScore() != null) {
                    double norm = clamp01(gh.getScore() / 100.0);
                    scoreMap.computeIfAbsent(sid, k -> new HashMap<>())
                            .merge(lid, norm, Math::max);
                }
                playCountMap.computeIfAbsent(sid, k -> new HashMap<>()).merge(lid, 1, Integer::sum);
            }
        }

        Set<Long> allStudentIds = new HashSet<>();
        allStudentIds.addAll(completionMap.keySet());
        allStudentIds.addAll(scoreMap.keySet());
        allStudentIds.addAll(playCountMap.keySet());

        Map<Long, Map<Long, Double>> matrix = new HashMap<>();
        for (Long sid : allStudentIds) {
            Set<Long> lessonIds = new HashSet<>();
            lessonIds.addAll(completionMap.getOrDefault(sid, Map.of()).keySet());
            lessonIds.addAll(scoreMap.getOrDefault(sid, Map.of()).keySet());
            lessonIds.addAll(playCountMap.getOrDefault(sid, Map.of()).keySet());

            Map<Long, Double> row = new HashMap<>();
            for (Long lid : lessonIds) {
                double completed = completionMap.getOrDefault(sid, Map.of()).getOrDefault(lid, 0);
                double score = scoreMap.getOrDefault(sid, Map.of()).getOrDefault(lid, 0.5);
                int plays = playCountMap.getOrDefault(sid, Map.of()).getOrDefault(lid, 1);
                double engagement = Math.min(1.0, plays / 3.0);
                double value = 0.40 * completed + 0.45 * score + 0.15 * engagement;
                row.put(lid, clamp01(value));
            }
            if (!row.isEmpty()) {
                matrix.put(sid, row);
            }
        }
        return matrix;
    }

    public double cosineSimilarity(Map<Long, Double> vecA, Map<Long, Double> vecB) {
        if (vecA == null || vecB == null || vecA.isEmpty() || vecB.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (Map.Entry<Long, Double> entry : vecA.entrySet()) {
            double a = entry.getValue();
            normA += a * a;
            Double b = vecB.get(entry.getKey());
            if (b != null) {
                dot += a * b;
            }
        }
        for (double b : vecB.values()) {
            normB += b * b;
        }
        if (normA <= 0.0 || normB <= 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    private record PeerSimilarity(Long studentId, double similarity) {}

    /** Privacy-safe aggregated prediction; contains zero peer PII. */
    public record CollaborativePrediction(Long lessonId, double predictedRelevanceScore, int supportingPeerCount) {}
}
