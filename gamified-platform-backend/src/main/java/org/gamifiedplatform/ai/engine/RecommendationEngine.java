package org.gamifiedplatform.ai.engine;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.service.StudentPerformanceService;
import org.gamifiedplatform.service.StudentPerformanceService.GamePerformance;
import org.gamifiedplatform.service.StudentPerformanceService.StudentPerformanceSummary;
import org.gamifiedplatform.service.StudentPerformanceService.SubjectPerformance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Weighted multi-factor personalized learning recommendation engine.
 *
 * Normalized component scores in [0.0, 1.0] are combined as:
 *   score = w_weak * weakTopicFactor
 *         + w_quiz * quizPerformanceFactor
 *         + w_comp * completionFactor
 *         + w_game * gamePerformanceFactor
 *         + w_rec  * recencyFactor
 *         + w_prog * progressionFactor
 *
 * Missing scores are treated neutrally (never penalized as poor performance),
 * and already-mastered lessons (bestScore >= masteryThreshold) are excluded from repeated practice.
 */
@Component
@RequiredArgsConstructor
public class RecommendationEngine {

    private final StudentPerformanceService performanceService;
    private final LessonRepository lessonRepo;

    @Value("${ai.rec.weight.weak-topic:0.35}")
    private double weightWeakTopic = 0.35;

    @Value("${ai.rec.weight.quiz-performance:0.25}")
    private double weightQuizPerformance = 0.25;

    @Value("${ai.rec.weight.completion:0.15}")
    private double weightCompletion = 0.15;

    @Value("${ai.rec.weight.game-performance:0.10}")
    private double weightGamePerformance = 0.10;

    @Value("${ai.rec.weight.recency:0.10}")
    private double weightRecency = 0.10;

    @Value("${ai.rec.weight.progression:0.05}")
    private double weightProgression = 0.05;

    @Value("${ai.rec.mastery-threshold:85}")
    private int masteryThreshold = 85;

    public List<LearningRecommendation> computeRecommendations(Student student) {
        StudentPerformanceSummary perf = performanceService.analyzeStudent(student);
        List<LearningRecommendation> candidates = new ArrayList<>();
        Set<Long> selectedLessonIds = new HashSet<>();
        Set<String> seenKeys = new HashSet<>();

        // 1. PRACTICE_AGAIN for attempted lessons with effective score < 70%
        for (Progress wp : perf.weakLessons()) {
            Lesson l = wp.getLesson();
            if (l == null || l.getLessonId() == null) continue;
            Integer effScore = StudentPerformanceService.effectiveScore(wp);
            if (effScore == null || effScore >= 70) continue;

            GameType gameType = l.getGameType() != null ? l.getGameType() : GameType.BALLOON_POP;
            GamePerformance gp = perf.gameStats().get(gameType);

            double weakFactor = clamp01((70.0 - effScore) / 70.0);
            double quizFactor = clamp01((100.0 - effScore) / 100.0);
            double completionFactor = "COMPLETED".equalsIgnoreCase(wp.getStatus()) ? 0.5 : 1.0;
            double gameFactor = computeGameFactor(gp);
            double recencyFactor = computeRecencyFactor(wp.getCompletedAt(), 0.7);
            double progressionFactor = 0.85;

            double weightedScore = combineNormalized(
                    weakFactor, quizFactor, completionFactor, gameFactor, recencyFactor, progressionFactor
            );

            int attempts = perf.attemptCounts().getOrDefault(l.getLessonId(), 1);
            String subjectTitle = l.getCourse() != null ? l.getCourse().getTitle() : "Core Concepts";
            String reason = String.format(
                    "You scored %d%% on %s across %d attempt%s. Revising and practicing with %s can strengthen this chapter.",
                    effScore, l.getTitle(), attempts, attempts > 1 ? "s" : "", formatGameName(gameType.name())
            );

            addCandidate(candidates, seenKeys, selectedLessonIds, LearningRecommendation.builder()
                    .student(student)
                    .lesson(l)
                    .recommendationType("PRACTICE_AGAIN")
                    .title("Practice: " + l.getTitle())
                    .description("Targeted practice to improve your quiz score from " + effScore + "% toward mastery.")
                    .subject(subjectTitle)
                    .suggestedGame(gameType.name())
                    .score(roundScore(weightedScore))
                    .priority((int) Math.round(weightedScore))
                    .reason(reason)
                    .source("SERVER")
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        // 2. NEXT_LESSON for incomplete lessons (grade-matched courses prioritized first; missing scores stay neutral)
        List<Course> orderedCourses = orderCoursesForStudent(perf.allCourses(), student.getStudentClass());
        for (Course course : orderedCourses) {
            List<Lesson> lessons = course.getLessons();
            if (lessons == null) continue;
            for (Lesson lesson : lessons) {
                if (!perf.completedLessonIds().contains(lesson.getLessonId())
                        && !selectedLessonIds.contains(lesson.getLessonId())) {
                    GameType gameType = lesson.getGameType() != null ? lesson.getGameType() : GameType.BALLOON_POP;
                    GamePerformance gp = perf.gameStats().get(gameType);

                    // Neutral quiz/weak factors (0.5) when lesson has not been attempted yet
                    double weightedScore = combineNormalized(
                            0.50,
                            0.50,
                            1.00,
                            computeGameFactor(gp),
                            0.60,
                            1.00
                    );

                    SubjectPerformance sp = perf.subjectStats().get(course.getCourseId());
                    String progressContext = (sp != null && sp.totalLessons() > 0)
                            ? String.format(" (%d of %d lessons completed in %s)", sp.completedLessons(), sp.totalLessons(), course.getTitle())
                            : "";

                    addCandidate(candidates, seenKeys, selectedLessonIds, LearningRecommendation.builder()
                            .student(student)
                            .lesson(lesson)
                            .recommendationType("NEXT_LESSON")
                            .title("Next: " + lesson.getTitle())
                            .description("Continue your learning path in " + course.getTitle() + " via " + formatGameName(gameType.name()) + ".")
                            .subject(course.getTitle())
                            .suggestedGame(gameType.name())
                            .score(roundScore(weightedScore))
                            .priority((int) Math.round(weightedScore))
                            .reason("Up next in your curriculum" + progressContext + ". Complete " + lesson.getTitle() + " to keep progressing.")
                            .source("SERVER")
                            .createdAt(LocalDateTime.now())
                            .build());
                    break;
                }
            }
        }

        // 3. REVISION_LESSON for completed lessons >= 2 days old that are below masteryThreshold
        for (Progress p : perf.lessonProgressMap().values()) {
            Lesson l = p.getLesson();
            if (l == null || selectedLessonIds.contains(l.getLessonId())) continue;
            if (!"COMPLETED".equalsIgnoreCase(p.getStatus()) || p.getCompletedAt() == null) continue;
            Integer eff = StudentPerformanceService.effectiveScore(p);
            if (eff != null && eff >= masteryThreshold) continue; // Do not repeatedly suggest mastered lessons

            long daysOld = Duration.between(p.getCompletedAt(), LocalDateTime.now()).toDays();
            if (daysOld >= 2) {
                GameType gt = l.getGameType() != null ? l.getGameType() : GameType.BALLOON_POP;
                double quizFactor = eff != null ? clamp01((100.0 - eff) / 100.0) : 0.4;
                double recencyFactor = clamp01(daysOld / 7.0);
                double weightedScore = combineNormalized(0.30, quizFactor, 0.35, 0.40, recencyFactor, 0.50);

                String scoreNote = eff != null ? " (best score: " + eff + "%)" : "";
                addCandidate(candidates, seenKeys, selectedLessonIds, LearningRecommendation.builder()
                        .student(student)
                        .lesson(l)
                        .recommendationType("REVISION_LESSON")
                        .title("Revise: " + l.getTitle())
                        .description("Spaced-repetition review to keep this chapter fresh.")
                        .subject(l.getCourse() != null ? l.getCourse().getTitle() : "Revision")
                        .suggestedGame(gt.name())
                        .score(roundScore(weightedScore))
                        .priority((int) Math.round(weightedScore))
                        .reason(String.format("It has been %d days since you completed %s%s. A quick revision will strengthen long-term retention.",
                                daysOld, l.getTitle(), scoreNote))
                        .source("SERVER")
                        .createdAt(LocalDateTime.now())
                        .build());
                break;
            }
        }

        // 4. SUGGESTED_GAME based on least-played / lowest-scoring GameType on non-mastered lessons
        List<Lesson> allLessons = !orderedCourses.isEmpty()
                ? orderedCourses.stream().filter(c -> c.getLessons() != null).flatMap(c -> c.getLessons().stream()).toList()
                : lessonRepo.findAll();

        GamePerformance targetGame = perf.gameStats().values().stream()
                .min(Comparator.comparingLong(GamePerformance::playCount)
                        .thenComparingDouble(gp -> gp.averageScore().orElse(50.0)))
                .orElse(null);

        if (targetGame != null && !allLessons.isEmpty()) {
            Optional<Lesson> matchingLesson = allLessons.stream()
                    .filter(l -> l.getGameType() == targetGame.gameType())
                    .filter(l -> !perf.completedLessonIds().contains(l.getLessonId()))
                    .filter(l -> !selectedLessonIds.contains(l.getLessonId()))
                    .findFirst()
                    .or(() -> allLessons.stream()
                            .filter(l -> l.getGameType() == targetGame.gameType())
                            .filter(l -> !isMastered(perf.lessonProgressMap().get(l.getLessonId())))
                            .filter(l -> !selectedLessonIds.contains(l.getLessonId()))
                            .findFirst())
                    .or(() -> allLessons.stream()
                            .filter(l -> !isMastered(perf.lessonProgressMap().get(l.getLessonId())))
                            .filter(l -> !selectedLessonIds.contains(l.getLessonId()))
                            .findFirst());

            if (matchingLesson.isPresent()) {
                Lesson sgl = matchingLesson.get();
                GameType chosenGame = sgl.getGameType() != null ? sgl.getGameType() : targetGame.gameType();
                GamePerformance chosenStats = perf.gameStats().getOrDefault(chosenGame, targetGame);
                double gameFactor = computeGameFactor(chosenStats);
                double weightedScore = combineNormalized(0.35, 0.45, 0.70, gameFactor, 0.55, 0.75);

                String reason = chosenStats.playCount() == 0
                        ? String.format("You have not played %s yet. Try it in %s to diversify your practice.",
                        formatGameName(chosenGame.name()), sgl.getTitle())
                        : String.format("You have played %s %d time%s%s. Practice %s to sharpen skills in this format.",
                        formatGameName(chosenGame.name()),
                        chosenStats.playCount(),
                        chosenStats.playCount() > 1 ? "s" : "",
                        chosenStats.averageScore().isPresent()
                                ? String.format(" (avg %d%%)", Math.round(chosenStats.averageScore().getAsDouble()))
                                : "",
                        sgl.getTitle());

                addCandidate(candidates, seenKeys, selectedLessonIds, LearningRecommendation.builder()
                        .student(student)
                        .lesson(sgl)
                        .recommendationType("SUGGESTED_GAME")
                        .title("Play " + formatGameName(chosenGame.name()))
                        .description("Interactive " + formatGameName(chosenGame.name()) + " challenge for " + sgl.getTitle() + ".")
                        .subject(sgl.getCourse() != null ? sgl.getCourse().getTitle() : "Interactive Challenge")
                        .suggestedGame(chosenGame.name())
                        .score(roundScore(weightedScore))
                        .priority((int) Math.round(weightedScore))
                        .reason(reason)
                        .source("SERVER")
                        .createdAt(LocalDateTime.now())
                        .build());
            }
        }

        // 5. SUGGESTED_SUBJECT for an under-explored or lowest-completion subject
        for (SubjectPerformance sp : perf.subjectStats().values()) {
            Course c = sp.course();
            if (c.getLessons() == null || c.getLessons().isEmpty()) continue;
            if (sp.completedLessons() >= sp.totalLessons()) continue;

            Optional<Lesson> starter = c.getLessons().stream()
                    .filter(l -> !perf.completedLessonIds().contains(l.getLessonId()))
                    .filter(l -> !selectedLessonIds.contains(l.getLessonId()))
                    .findFirst();
            if (starter.isEmpty()) continue;

            Lesson l = starter.get();
            GameType gt = l.getGameType() != null ? l.getGameType() : GameType.BALLOON_POP;
            double completionRatio = sp.totalLessons() > 0 ? (double) sp.completedLessons() / sp.totalLessons() : 0.0;
            double weightedScore = combineNormalized(0.25, 0.45, 1.0 - completionRatio, 0.50, 0.50, 0.70);

            String reason = sp.attemptedQuizzes() == 0
                    ? String.format("You have not started %s yet (%d lessons available). Begin with %s!",
                    c.getTitle(), sp.totalLessons(), l.getTitle())
                    : String.format("You have completed %d of %d lessons in %s%s. Continue exploring with %s.",
                    sp.completedLessons(), sp.totalLessons(), c.getTitle(),
                    sp.averageScore().isPresent() ? String.format(" (avg %d%%)", Math.round(sp.averageScore().getAsDouble())) : "",
                    l.getTitle());

            addCandidate(candidates, seenKeys, selectedLessonIds, LearningRecommendation.builder()
                    .student(student)
                    .lesson(l)
                    .recommendationType("SUGGESTED_SUBJECT")
                    .title("Explore: " + c.getTitle())
                    .description("Broaden your subject mastery starting with " + l.getTitle() + ".")
                    .subject(c.getTitle())
                    .suggestedGame(gt.name())
                    .score(roundScore(weightedScore))
                    .priority((int) Math.round(weightedScore))
                    .reason(reason)
                    .source("SERVER")
                    .createdAt(LocalDateTime.now())
                    .build());
            break;
        }

        return candidates.stream()
                .sorted(Comparator.comparingDouble((LearningRecommendation r) -> r.getScore() != null ? r.getScore() : 0.0).reversed())
                .limit(5)
                .toList();
    }

    private void addCandidate(List<LearningRecommendation> target,
                              Set<String> seenKeys,
                              Set<Long> selectedLessonIds,
                              LearningRecommendation rec) {
        Long lessonId = rec.getLesson() != null ? rec.getLesson().getLessonId() : null;
        String key = rec.getRecommendationType() + ":" + (lessonId != null ? lessonId : rec.getTitle());
        if (seenKeys.add(key)) {
            if (lessonId != null) {
                selectedLessonIds.add(lessonId);
            }
            target.add(rec);
        }
    }

    private boolean isMastered(Progress p) {
        if (p == null || !"COMPLETED".equalsIgnoreCase(p.getStatus())) {
            return false;
        }
        Integer eff = StudentPerformanceService.effectiveScore(p);
        return eff != null && eff >= masteryThreshold;
    }

    private List<Course> orderCoursesForStudent(List<Course> courses, String studentClass) {
        if (courses == null || courses.isEmpty()) return List.of();
        Integer gradeNum = parseGrade(studentClass);
        if (gradeNum == null) return courses;

        return courses.stream()
                .sorted(Comparator.comparingInt(c -> c.getGrade() != null && c.getGrade().equals(gradeNum) ? 0 : 1))
                .toList();
    }

    private Integer parseGrade(String studentClass) {
        if (studentClass == null) return null;
        String digits = studentClass.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private double computeGameFactor(GamePerformance gp) {
        if (gp == null || gp.playCount() == 0) {
            return 0.75; // Under-explored game format
        }
        return gp.averageScore().isPresent()
                ? clamp01((100.0 - gp.averageScore().getAsDouble()) / 100.0)
                : 0.50;
    }

    private double computeRecencyFactor(LocalDateTime timestamp, double fallbackIfMissing) {
        if (timestamp == null) return fallbackIfMissing;
        long days = Math.max(0, Duration.between(timestamp, LocalDateTime.now()).toDays());
        return clamp01(days / 7.0);
    }

    private double combineNormalized(double weakTopic,
                                     double quizPerf,
                                     double completion,
                                     double gamePerf,
                                     double recency,
                                     double progression) {
        double weightSum = weightWeakTopic + weightQuizPerformance + weightCompletion
                + weightGamePerformance + weightRecency + weightProgression;
        if (weightSum <= 0.0) {
            weightSum = 1.0;
        }
        double raw = (weightWeakTopic * clamp01(weakTopic)
                + weightQuizPerformance * clamp01(quizPerf)
                + weightCompletion * clamp01(completion)
                + weightGamePerformance * clamp01(gamePerf)
                + weightRecency * clamp01(recency)
                + weightProgression * clamp01(progression)) / weightSum;
        return raw * 100.0;
    }

    private double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private double roundScore(double score) {
        return Math.round(score * 10.0) / 10.0;
    }

    private String formatGameName(String raw) {
        if (raw == null) return "Game";
        return Arrays.stream(raw.split("_"))
                .filter(w -> !w.isEmpty())
                .map(w -> w.substring(0, 1).toUpperCase() + w.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }
}
