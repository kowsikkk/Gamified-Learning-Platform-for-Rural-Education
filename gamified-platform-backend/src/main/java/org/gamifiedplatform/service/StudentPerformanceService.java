package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.CourseRepository;
import org.gamifiedplatform.repository.GameHistoryRepository;
import org.gamifiedplatform.repository.ProgressRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Aggregates student quiz marks, best scores, lesson completions, game history,
 * weak chapters, and subject-wise performance without penalizing missing scores.
 */
@Service
@RequiredArgsConstructor
public class StudentPerformanceService {

    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final CourseRepository courseRepo;

    public StudentPerformanceSummary analyzeStudent(Student student) {
        Long studentId = student.getStudentId();
        List<Progress> rawProgress = progressRepo.findByStudent_StudentId(studentId);
        List<GameHistory> gameHistories = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
        List<Course> allCourses = courseRepo.findAll();

        // Deduplicate multiple Progress records per lesson by retaining highest bestScore / latest activity
        Map<Long, Progress> lessonProgressMap = new LinkedHashMap<>();
        for (Progress p : rawProgress) {
            if (p.getLesson() == null || p.getLesson().getLessonId() == null) {
                continue;
            }
            Long lid = p.getLesson().getLessonId();
            Progress existing = lessonProgressMap.get(lid);
            if (existing == null) {
                lessonProgressMap.put(lid, p);
            } else {
                int existingBest = effectiveScore(existing) != null ? effectiveScore(existing) : -1;
                int newBest = effectiveScore(p) != null ? effectiveScore(p) : -1;
                boolean newCompleted = "COMPLETED".equalsIgnoreCase(p.getStatus());
                boolean existingCompleted = "COMPLETED".equalsIgnoreCase(existing.getStatus());
                if ((newCompleted && !existingCompleted) || newBest > existingBest) {
                    lessonProgressMap.put(lid, p);
                }
            }
        }

        Set<Long> completedLessonIds = new HashSet<>();
        List<Progress> weakLessons = new ArrayList<>();
        Map<Long, Integer> attemptCounts = new HashMap<>();

        for (Progress p : rawProgress) {
            if (p.getLesson() != null && p.getLesson().getLessonId() != null) {
                attemptCounts.merge(p.getLesson().getLessonId(), 1, Integer::sum);
            }
        }

        for (Progress p : lessonProgressMap.values()) {
            Long lid = p.getLesson().getLessonId();
            if ("COMPLETED".equalsIgnoreCase(p.getStatus())) {
                completedLessonIds.add(lid);
            }
            Integer eff = effectiveScore(p);
            if (eff != null && eff < 70) {
                weakLessons.add(p);
            }
        }
        weakLessons.sort(Comparator.comparingInt(p -> effectiveScore(p) != null ? effectiveScore(p) : 100));

        // Subject / course performance (averages computed ONLY over attempted lessons)
        Map<Long, SubjectPerformance> subjectStats = new LinkedHashMap<>();
        for (Course course : allCourses) {
            List<Lesson> lessons = course.getLessons() != null ? course.getLessons() : List.of();
            int completedInCourse = 0;
            List<Integer> scores = new ArrayList<>();
            for (Lesson l : lessons) {
                Progress p = lessonProgressMap.get(l.getLessonId());
                if (p != null) {
                    if ("COMPLETED".equalsIgnoreCase(p.getStatus())) {
                        completedInCourse++;
                    }
                    Integer eff = effectiveScore(p);
                    if (eff != null) {
                        scores.add(eff);
                    }
                }
            }
            OptionalDouble avg = scores.isEmpty()
                    ? OptionalDouble.empty()
                    : scores.stream().mapToInt(Integer::intValue).average();
            subjectStats.put(course.getCourseId(), new SubjectPerformance(
                    course,
                    lessons.size(),
                    completedInCourse,
                    scores.size(),
                    avg
            ));
        }

        // Game type statistics
        Map<GameType, List<GameHistory>> byGameType = gameHistories.stream()
                .filter(g -> g.getGameType() != null)
                .collect(Collectors.groupingBy(GameHistory::getGameType));

        Map<GameType, GamePerformance> gameStats = new EnumMap<>(GameType.class);
        for (GameType gt : GameType.values()) {
            List<GameHistory> items = byGameType.getOrDefault(gt, List.of());
            OptionalDouble avgGameScore = items.stream()
                    .map(GameHistory::getScore)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .average();
            LocalDateTime lastPlayed = items.stream()
                    .map(GameHistory::getPlayedAt)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);
            gameStats.put(gt, new GamePerformance(gt, items.size(), avgGameScore, lastPlayed));
        }

        OptionalDouble overallQuizAvg = lessonProgressMap.values().stream()
                .map(StudentPerformanceService::effectiveScore)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average();

        LocalDateTime lastActivity = gameHistories.stream()
                .map(GameHistory::getPlayedAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(lessonProgressMap.values().stream()
                        .map(Progress::getCompletedAt)
                        .filter(Objects::nonNull)
                        .max(LocalDateTime::compareTo)
                        .orElse(null));

        return new StudentPerformanceSummary(
                student,
                allCourses,
                lessonProgressMap,
                completedLessonIds,
                weakLessons,
                attemptCounts,
                subjectStats,
                gameStats,
                overallQuizAvg,
                lastActivity
        );
    }

    public static Integer effectiveScore(Progress p) {
        if (p == null) return null;
        if (p.getBestScore() != null && p.getScore() != null) {
            return Math.max(p.getBestScore(), p.getScore());
        }
        return p.getBestScore() != null ? p.getBestScore() : p.getScore();
    }

    public record SubjectPerformance(
            Course course,
            int totalLessons,
            int completedLessons,
            int attemptedQuizzes,
            OptionalDouble averageScore
    ) {}

    public record GamePerformance(
            GameType gameType,
            long playCount,
            OptionalDouble averageScore,
            LocalDateTime lastPlayedAt
    ) {}

    public record StudentPerformanceSummary(
            Student student,
            List<Course> allCourses,
            Map<Long, Progress> lessonProgressMap,
            Set<Long> completedLessonIds,
            List<Progress> weakLessons,
            Map<Long, Integer> attemptCounts,
            Map<Long, SubjectPerformance> subjectStats,
            Map<GameType, GamePerformance> gameStats,
            OptionalDouble overallQuizAverage,
            LocalDateTime lastActivityAt
    ) {}
}
