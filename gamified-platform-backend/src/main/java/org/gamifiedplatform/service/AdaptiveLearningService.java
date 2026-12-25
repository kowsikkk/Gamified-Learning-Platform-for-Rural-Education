package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.AdaptiveRecommendationDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Deterministic, explainable adaptive learning engine.
 * Rules (configurable via application.properties):
 * - Mastery threshold (default >= 85%): advance to higher difficulty practice.
 * - Struggling threshold (default < 60%): recommend easier foundational practice.
 * - Variance threshold (default >= 25 points between recent attempts) or 60..84%: recommend revision.
 * Does not fabricate fake questions; recommends real eligible courses/lessons only.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdaptiveLearningService {

    private final LessonRepository lessonRepo;
    private final CourseRepository courseRepo;
    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;

    @Value("${adaptive.mastery-threshold:85}")
    private double masteryThreshold;

    @Value("${adaptive.struggling-threshold:60}")
    private double strugglingThreshold;

    @Value("${adaptive.variance-threshold:25}")
    private double varianceThreshold;

    public AdaptiveRecommendationDto evaluateForLesson(Student student, Long lessonId) {
        Lesson lesson = lessonRepo.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("Lesson not found: " + lessonId));

        String currentDiff = normalizeDiff(lesson.getCourse() != null ? lesson.getCourse().getDifficulty() : "EASY");
        Integer grade = lesson.getCourse() != null ? lesson.getCourse().getGrade() : StudentAccessService.extractGrade(student.getStudentClass());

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

        String recommendedDiff;
        String action;
        String explanation;
        boolean mastered = false;

        if (attemptCount == 0 && progressRows.isEmpty()) {
            recommendedDiff = "EASY";
            action = "START_FOUNDATION";
            explanation = "No attempts recorded yet for this lesson. Starting with foundational Easy practice is recommended.";
        } else if (recentAccuracy < strugglingThreshold) {
            recommendedDiff = stepDown(currentDiff);
            action = "PRACTICE_EASIER";
            explanation = String.format(
                    "Recent accuracy is %.1f%% (below the %.0f%% threshold) across %d attempt(s). Switching to %s practice builds core understanding.",
                    recentAccuracy, strugglingThreshold, Math.max(attemptCount, 1), recommendedDiff);
        } else if (recentAccuracy >= masteryThreshold && variance < varianceThreshold) {
            recommendedDiff = stepUp(currentDiff);
            action = "ADVANCE_CHALLENGE";
            mastered = true;
            explanation = String.format(
                    "Consistent mastery achieved at %.1f%% (>= %.0f%% threshold, score spread %.0f). Ready for %s challenge content.",
                    recentAccuracy, masteryThreshold, variance, recommendedDiff);
        } else if (variance >= varianceThreshold) {
            recommendedDiff = currentDiff;
            action = "MAINTAIN_AND_REVISE";
            explanation = String.format(
                    "Performance varies widely across attempts (spread %.0f >= %.0f). Revise this %s lesson to stabilize mastery before advancing.",
                    variance, varianceThreshold, currentDiff);
        } else {
            recommendedDiff = currentDiff;
            action = "MAINTAIN_AND_REVISE";
            explanation = String.format(
                    "Good progress at %.1f%% (approaching %.0f%% mastery). Revising key concepts at %s level will reinforce retention.",
                    recentAccuracy, masteryThreshold, currentDiff);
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
                .build();
    }

    public List<AdaptiveRecommendationDto> getOverviewForStudent(Student student) {
        Set<Long> lessonIds = new LinkedHashSet<>();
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

    private String stepDown(String diff) {
        return switch (diff) {
            case "HARD" -> "MEDIUM";
            default -> "EASY";
        };
    }

    private String stepUp(String diff) {
        return switch (diff) {
            case "EASY" -> "MEDIUM";
            default -> "HARD";
        };
    }
}
