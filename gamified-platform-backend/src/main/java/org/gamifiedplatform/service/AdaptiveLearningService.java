package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.AdaptiveRecommendationDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Probabilistic adaptive difficulty engine powered by Bayesian Knowledge Tracing (BKT).
 *
 * Replaces fixed score-threshold rules with topic-wise posterior mastery probability P(L_t)
 * maintained by {@link BayesianKnowledgeTracingService}.
 *
 * Preserves grade eligibility restrictions and never fabricates fake questions.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdaptiveLearningService {

    private final LessonRepository lessonRepo;
    private final CourseRepository courseRepo;
    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final BayesianKnowledgeTracingService bktService;

    public AdaptiveRecommendationDto evaluateForLesson(Student student, Long lessonId) {
        Lesson lesson = lessonRepo.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("Lesson not found: " + lessonId));

        String currentDiff = normalizeDiff(lesson.getCourse() != null ? lesson.getCourse().getDifficulty() : "EASY");
        Integer grade = lesson.getCourse() != null
                ? lesson.getCourse().getGrade()
                : StudentAccessService.extractGrade(student.getStudentClass());

        StudentKnowledgeState state = bktService.getOrDefaultState(student, lesson);
        double pMastery = state.getMasteryProbability() != null ? state.getMasteryProbability() : bktService.getPInit();
        int obsCount = state.getObservationCount() != null ? state.getObservationCount() : 0;

        List<GameHistory> attempts = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(student.getStudentId()).stream()
                .filter(g -> g.getLesson() != null && lessonId.equals(g.getLesson().getLessonId()))
                .limit(5)
                .toList();

        List<Progress> progressRows = progressRepo.findByStudent_StudentIdAndLesson_LessonId(student.getStudentId(), lessonId);
        double bestScore = progressRows.stream()
                .mapToDouble(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                .max().orElse(0.0);

        int attemptCount = attempts.size();
        double recentAccuracy = attempts.isEmpty() ? bestScore
                : attempts.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).average().orElse(0.0);

        double variance = 0.0;
        if (attempts.size() >= 2) {
            int min = attempts.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).min().orElse(0);
            int max = attempts.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).max().orElse(0);
            variance = max - min;
        }

        String recommendedDiff = bktService.selectDifficulty(pMastery, obsCount);
        String action = bktService.selectAction(pMastery, obsCount);
        boolean mastered = obsCount > 0 && pMastery >= bktService.getMasteryThreshold();
        int masteryPct = (int) Math.round(pMastery * 100.0);

        String explanation;
        if (obsCount == 0) {
            explanation = String.format(
                    "BKT cold-start prior P(L₀) = %.0f%% (configured initial assumption; no verified observations yet). Starting with Easy foundational practice.",
                    pMastery * 100.0);
        } else if ("ADVANCE_CHALLENGE".equals(action)) {
            explanation = String.format(
                    "BKT estimates %d%% topic mastery (P(L) = %.3f >= %.2f) after %d verified question observation(s). Ready for Hard challenge exercises.",
                    masteryPct, pMastery, bktService.getMasteryThreshold(), obsCount);
        } else if ("PRACTICE_EASIER".equals(action)) {
            explanation = String.format(
                    "BKT estimates %d%% topic mastery (P(L) = %.3f < %.2f) after %d verified observation(s). Easy guided practice is recommended to build confidence.",
                    masteryPct, pMastery, bktService.getDevelopingThreshold(), obsCount);
        } else {
            explanation = String.format(
                    "BKT estimates %d%% developing mastery (P(L) = %.3f) after %d verified observation(s). Medium practice reinforces retention toward %.0f%% mastery.",
                    masteryPct, pMastery, obsCount, bktService.getMasteryThreshold() * 100.0);
        }

        List<Map<String, Object>> alternatives = findEligiblePractice(lesson, grade, recommendedDiff);

        return AdaptiveRecommendationDto.builder()
                .lessonId(lessonId)
                .lessonTitle(lesson.getTitle())
                .currentDifficulty(currentDiff)
                .recommendedDifficulty(recommendedDiff)
                .action(action)
                .recentAccuracy(Math.round(recentAccuracy * 10.0) / 10.0)
                .attemptCount(attemptCount)
                .scoreVariance(Math.round(variance * 10.0) / 10.0)
                .masteryAchieved(mastered)
                .explanation(explanation)
                .alternativePractice(alternatives)
                .algorithm("BKT")
                .topicKey(state.getTopicKey())
                .masteryProbability(Math.round(pMastery * 10000.0) / 10000.0)
                .pInit(state.getPInit())
                .pLearn(state.getPLearn())
                .pGuess(state.getPGuess())
                .pSlip(state.getPSlip())
                .observationCount(obsCount)
                .parameterSource(state.getParameterSource())
                .build();
    }

    public List<AdaptiveRecommendationDto> getOverviewForStudent(Student student) {
        Set<Long> lessonIds = new LinkedHashSet<>();
        for (StudentKnowledgeState s : bktService.getStudentStates(student.getStudentId())) {
            if (s.getLesson() != null && s.getLesson().getLessonId() != null) {
                lessonIds.add(s.getLesson().getLessonId());
            }
        }
        progressRepo.findByStudent_StudentId(student.getStudentId()).stream()
                .filter(p -> p.getLesson() != null && p.getLesson().getLessonId() != null)
                .forEach(p -> lessonIds.add(p.getLesson().getLessonId()));
        gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(student.getStudentId()).stream()
                .filter(g -> g.getLesson() != null && g.getLesson().getLessonId() != null)
                .forEach(g -> lessonIds.add(g.getLesson().getLessonId()));

        List<AdaptiveRecommendationDto> results = new ArrayList<>();
        for (Long lid : lessonIds) {
            results.add(evaluateForLesson(student, lid));
        }
        return results;
    }

    private List<Map<String, Object>> findEligiblePractice(Lesson currentLesson, Integer grade, String targetDifficulty) {
        List<Course> eligibleCourses = (grade != null) ? courseRepo.findByGrade(grade) : courseRepo.findAll();
        if (eligibleCourses.isEmpty()) {
            return List.of();
        }

        List<Map<String, Object>> matches = new ArrayList<>();
        for (Course course : eligibleCourses) {
            String courseDiff = normalizeDiff(course.getDifficulty());
            if (!targetDifficulty.equals(courseDiff)) continue;
            if (course.getLessons() == null) continue;
            for (Lesson l : course.getLessons()) {
                if (l.getLessonId().equals(currentLesson.getLessonId())) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("lessonId", l.getLessonId());
                item.put("title", l.getTitle());
                item.put("courseTitle", course.getTitle());
                item.put("difficulty", courseDiff);
                matches.add(item);
                if (matches.size() >= 3) return matches;
            }
        }
        return matches;
    }

    private String normalizeDiff(String raw) {
        if (raw == null || raw.isBlank()) return "EASY";
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "HARD" -> "HARD";
            case "MEDIUM" -> "MEDIUM";
            default -> "EASY";
        };
    }
}
