package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.AdminAnalyticsDto;
import org.gamifiedplatform.dto.ParentAnalyticsDto;
import org.gamifiedplatform.dto.TeacherAnalyticsDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Pure database-driven analytics service. Contains zero hardcoded demo metrics or fake fallback statistics.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

    private final StudentRepository studentRepo;
    private final TeacherRepository teacherRepo;
    private final ParentRepository parentRepo;
    private final CourseRepository courseRepo;
    private final LessonRepository lessonRepo;
    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final QuizAttemptRepository quizAttemptRepo;
    private final StudentAchievementRepository achievementRepo;
    private final DailyStreakRepository dailyStreakRepo;
    private final StudentAccessService studentAccessService;

    public Map<String, Object> getStudentAnalytics(Student student) {
        List<Progress> progressList = progressRepo.findByStudent_StudentId(student.getStudentId());
        List<GameHistory> games = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(student.getStudentId());

        long completed = progressList.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()) && p.getLesson() != null)
                .map(p -> p.getLesson().getLessonId())
                .distinct().count();

        double avgAccuracy = games.isEmpty()
                ? progressList.stream().mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : 0).average().orElse(0.0)
                : games.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).average().orElse(0.0);

        int totalTimeSeconds = games.stream().mapToInt(g -> g.getTimeSpentSeconds() != null ? g.getTimeSpentSeconds() : 0).sum();

        Integer grade = StudentAccessService.extractGrade(student.getStudentClass());
        List<Course> courses = (grade != null) ? courseRepo.findByGrade(grade) : courseRepo.findAll();

        List<Map<String, Object>> subjectPerformance = new ArrayList<>();
        List<Map<String, Object>> weakTopics = new ArrayList<>();
        for (Course c : courses) {
            List<Lesson> lessons = c.getLessons() != null ? c.getLessons() : List.of();
            Set<Long> lessonIds = lessons.stream().map(Lesson::getLessonId).collect(Collectors.toSet());
            List<Progress> cp = progressList.stream()
                    .filter(p -> p.getLesson() != null && lessonIds.contains(p.getLesson().getLessonId()))
                    .toList();
            long cCompleted = cp.stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();
            double cAvg = cp.stream().mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                    .average().orElse(0.0);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("courseId", c.getCourseId());
            row.put("subject", c.getTitle());
            row.put("averageScore", Math.round(cAvg * 10.0) / 10.0);
            row.put("completed", cCompleted);
            row.put("totalLessons", lessons.size());
            subjectPerformance.add(row);

            for (Progress p : cp) {
                int sc = p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0);
                if (sc < 60 && p.getLesson() != null) {
                    weakTopics.add(Map.of(
                            "lessonId", p.getLesson().getLessonId(),
                            "title", p.getLesson().getTitle(),
                            "score", sc
                    ));
                }
            }
        }

        // XP progression over last 10 attempts (chronological)
        List<GameHistory> chronological = new ArrayList<>(games.stream().limit(10).toList());
        Collections.reverse(chronological);
        List<Map<String, Object>> xpProgression = chronological.stream().map(g -> Map.<String, Object>of(
                "date", g.getPlayedAt() != null ? g.getPlayedAt().toLocalDate().toString() : "",
                "xp", g.getXpEarned() != null ? g.getXpEarned() : 0,
                "score", g.getScore() != null ? g.getScore() : 0
        )).toList();

        long totalAssignedLessons = courses.stream()
                .mapToLong(c -> c.getLessons() != null ? c.getLessons().size() : 0).sum();
        double completionRate = totalAssignedLessons > 0 ? Math.round((completed * 1000.0) / totalAssignedLessons) / 10.0 : 0.0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("quizAccuracy", Math.round(avgAccuracy * 10.0) / 10.0);
        out.put("gameCompletionRate", completionRate);
        out.put("completedLessons", completed);
        out.put("totalLessons", totalAssignedLessons);
        out.put("totalGamesPlayed", games.size());
        out.put("learningTimeSeconds", totalTimeSeconds);
        out.put("subjectPerformance", subjectPerformance);
        out.put("weakTopics", weakTopics);
        out.put("xpProgression", xpProgression);
        return out;
    }

    public TeacherAnalyticsDto getTeacherAnalytics(String teacherEmail) {
        Teacher teacher = teacherRepo.findByEmail(teacherEmail.trim().toLowerCase()).orElse(null);

        // Teachers with no account or no assigned courses MUST receive zero/empty metrics, never global data.
        if (teacher == null) {
            return emptyTeacherAnalytics();
        }

        List<Course> teacherCourses = courseRepo.findByTeacher_TeacherId(teacher.getTeacherId());
        if (teacherCourses.isEmpty()) {
            return emptyTeacherAnalytics();
        }

        List<Long> lessonIds = teacherCourses.stream()
                .filter(c -> c.getLessons() != null)
                .flatMap(c -> c.getLessons().stream())
                .map(Lesson::getLessonId)
                .toList();

        List<Progress> scopedProgress = lessonIds.isEmpty() ? List.of() : progressRepo.findByLesson_LessonIdIn(lessonIds);
        List<GameHistory> scopedGames = lessonIds.isEmpty() ? List.of() : gameHistoryRepo.findByLesson_LessonIdIn(lessonIds);
        List<Student> authorizedStudents = studentAccessService.getAuthorizedStudentsForTeacher(teacherEmail);

        double avgScore = scopedProgress.stream()
                .mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                .average().orElse(0.0);

        int avgCompletionTime = (int) Math.round(scopedGames.stream()
                .filter(g -> g.getTimeSpentSeconds() != null && g.getTimeSpentSeconds() > 0)
                .mapToInt(GameHistory::getTimeSpentSeconds)
                .average().orElse(0.0));

        List<Map<String, Object>> topStudents = authorizedStudents.stream()
                .sorted((a, b) -> Integer.compare(b.getXp() != null ? b.getXp() : 0, a.getXp() != null ? a.getXp() : 0))
                .limit(5)
                .map(s -> Map.<String, Object>of(
                        "name", s.getName() != null ? s.getName() : "Student",
                        "school", s.getSchool() != null ? s.getSchool() : "—",
                        "xp", s.getXp() != null ? s.getXp() : 0,
                        "level", s.getLevel() != null ? s.getLevel() : 1,
                        "class", s.getStudentClass() != null ? s.getStudentClass() : "—"
                ))
                .toList();

        Map<Lesson, List<Progress>> progressByLesson = scopedProgress.stream()
                .filter(p -> p.getLesson() != null)
                .collect(Collectors.groupingBy(Progress::getLesson));

        List<Map<String, Object>> weakLessons = new ArrayList<>();
        List<Map<String, Object>> strongLessons = new ArrayList<>();
        for (Map.Entry<Lesson, List<Progress>> entry : progressByLesson.entrySet()) {
            Lesson l = entry.getKey();
            double lAvg = entry.getValue().stream()
                    .mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                    .average().orElse(0.0);
            Map<String, Object> map = Map.of(
                    "lessonId", l.getLessonId(),
                    "title", l.getTitle() != null ? l.getTitle() : "Lesson",
                    "averageScore", Math.round(lAvg),
                    "attempts", entry.getValue().size()
            );
            if (lAvg < 60) weakLessons.add(map);
            if (lAvg >= 80) strongLessons.add(map);
        }

        Map<String, Integer> gameTypeStats = new HashMap<>();
        for (GameHistory gh : scopedGames) {
            String type = gh.getGameType() != null ? gh.getGameType().name() : "BALLOON_POP";
            gameTypeStats.put(type, gameTypeStats.getOrDefault(type, 0) + 1);
        }

        long attemptedCount = lessonIds.isEmpty() ? 0 : quizAttemptRepo.findByLesson_LessonIdIn(lessonIds).size();

        return TeacherAnalyticsDto.builder()
                .classAverageScore(Math.round(avgScore * 10.0) / 10.0)
                .totalStudentsEnrolled(authorizedStudents.size())
                .totalLessonsPublished(lessonIds.size())
                .totalQuizzesAttempted((int) Math.max(attemptedCount, scopedProgress.size()))
                .averageCompletionTimeSeconds(avgCompletionTime)
                .topStudents(topStudents)
                .weakLessons(weakLessons)
                .strongLessons(strongLessons)
                .gameTypeStats(gameTypeStats)
                .recentActivity(scopedProgress.stream().limit(8).map(p -> Map.<String, Object>of(
                        "studentName", p.getStudent() != null && p.getStudent().getName() != null ? p.getStudent().getName() : "Student",
                        "lessonTitle", p.getLesson() != null && p.getLesson().getTitle() != null ? p.getLesson().getTitle() : "Lesson",
                        "score", p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0),
                        "status", p.getStatus() != null ? p.getStatus() : "COMPLETED"
                )).toList())
                .build();
    }

    private TeacherAnalyticsDto emptyTeacherAnalytics() {
        return TeacherAnalyticsDto.builder()
                .classAverageScore(0.0)
                .totalStudentsEnrolled(0)
                .totalLessonsPublished(0)
                .totalQuizzesAttempted(0)
                .averageCompletionTimeSeconds(0)
                .topStudents(List.of())
                .weakLessons(List.of())
                .strongLessons(List.of())
                .gameTypeStats(Map.of())
                .recentActivity(List.of())
                .build();
    }

    public ParentAnalyticsDto getParentAnalytics(String parentEmail) {
        return getParentAnalytics(parentEmail, null);
    }

    public ParentAnalyticsDto getParentAnalytics(String parentEmail, Long studentId) {
        Parent parent = parentRepo.findByEmail(parentEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Parent not found"));

        List<Student> children = studentRepo.findAllByParent_ParentIdOrderByStudentIdAsc(parent.getParentId()).stream()
                .filter(c -> !Boolean.FALSE.equals(c.getParentLinkVerified()))
                .toList();

        Student student;
        if (studentId != null) {
            student = children.stream()
                    .filter(c -> studentId.equals(c.getStudentId()))
                    .findFirst()
                    .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Unauthorized child access"));
        } else {
            student = children.isEmpty() ? null : children.get(0);
        }

        if (student == null) {
            return ParentAnalyticsDto.builder()
                    .childName("No verified child linked")
                    .childLevel(1)
                    .childXp(0)
                    .childCoins(0)
                    .currentStreak(0)
                    .completedLessons(0)
                    .totalLessons(0)
                    .averageScore(0.0)
                    .estimatedLearningHours(0.0)
                    .weeklyProgress(Collections.emptyList())
                    .recentAchievements(Collections.emptyList())
                    .subjectBreakdown(Collections.emptyList())
                    .strengthAreas(Collections.emptyList())
                    .improvementAreas(Collections.emptyList())
                    .build();
        }

        List<Progress> progressList = progressRepo.findByStudent_StudentId(student.getStudentId());
        List<GameHistory> games = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(student.getStudentId());

        long completed = progressList.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()) && p.getLesson() != null)
                .map(p -> p.getLesson().getLessonId())
                .distinct().count();

        double avgScore = progressList.stream()
                .mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                .average().orElse(0.0);

        int totalSeconds = games.stream().mapToInt(g -> g.getTimeSpentSeconds() != null ? g.getTimeSpentSeconds() : 0).sum();
        double realHours = Math.round((totalSeconds / 3600.0) * 100.0) / 100.0;

        List<StudentAchievement> unlockedAchievements = achievementRepo.findByStudent_StudentId(student.getStudentId()).stream()
                .filter(sa -> Boolean.TRUE.equals(sa.getUnlocked()))
                .toList();

        List<Map<String, Object>> recentAchievements = unlockedAchievements.stream().limit(5).map(sa -> Map.<String, Object>of(
                "title", sa.getAchievement().getTitle(),
                "description", sa.getAchievement().getDescription(),
                "icon", sa.getAchievement().getIcon(),
                "unlockedAt", sa.getUnlockedAt() != null ? sa.getUnlockedAt().toString() : ""
        )).toList();

        // Real trailing 7-day learning activity computed from DB records (zero fake numbers)
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> weekly = new ArrayList<>();
        for (int offset = 6; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            long dayLessons = progressList.stream()
                    .filter(p -> p.getCompletedAt() != null && p.getCompletedAt().toLocalDate().equals(day))
                    .count();
            int dayXp = games.stream()
                    .filter(g -> g.getPlayedAt() != null && g.getPlayedAt().toLocalDate().equals(day))
                    .mapToInt(g -> g.getXpEarned() != null ? g.getXpEarned() : 0)
                    .sum();
            DayOfWeek dow = day.getDayOfWeek();
            weekly.add(Map.of(
                    "day", dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    "date", day.toString(),
                    "lessons", dayLessons,
                    "xp", dayXp
            ));
        }

        int streak = dailyStreakRepo.findByStudent_StudentId(student.getStudentId())
                .map(ds -> ds.getCurrentStreak() != null ? ds.getCurrentStreak() : 0)
                .orElse(0);

        Integer grade = StudentAccessService.extractGrade(student.getStudentClass());
        List<Course> studentCourses = (grade != null) ? courseRepo.findByGrade(grade) : courseRepo.findAll();

        long totalGradeLessons = studentCourses.stream()
                .filter(c -> c.getLessons() != null)
                .mapToInt(c -> c.getLessons().size())
                .sum();

        List<Map<String, Object>> subjectBreakdown = new ArrayList<>();
        List<String> strongList = new ArrayList<>();
        List<String> improveList = new ArrayList<>();

        for (Course course : studentCourses) {
            List<Lesson> cLessons = course.getLessons() != null ? course.getLessons() : List.of();
            Set<Long> cLessonIds = cLessons.stream().map(Lesson::getLessonId).collect(Collectors.toSet());
            List<Progress> cProgress = progressList.stream()
                    .filter(p -> p.getLesson() != null && cLessonIds.contains(p.getLesson().getLessonId()))
                    .toList();

            long cCompleted = cProgress.stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();
            double cAvgScore = cProgress.stream()
                    .mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                    .average().orElse(0.0);

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("subject", course.getTitle());
            entry.put("score", (int) Math.round(cAvgScore));
            entry.put("completed", (int) cCompleted);
            entry.put("totalLessons", cLessons.size());
            entry.put("difficulty", course.getDifficulty() != null ? course.getDifficulty() : "EASY");
            subjectBreakdown.add(entry);

            if (!cProgress.isEmpty() && cAvgScore >= 75) {
                strongList.add(course.getTitle() + " (" + Math.round(cAvgScore) + "%)");
            } else if (!cProgress.isEmpty() && cAvgScore < 60) {
                improveList.add(course.getTitle() + " needs revision (" + Math.round(cAvgScore) + "%)");
            } else if (!cLessons.isEmpty() && cCompleted < cLessons.size()) {
                improveList.add("Complete remaining " + (cLessons.size() - cCompleted) + " lesson(s) in " + course.getTitle());
            }
        }

        return ParentAnalyticsDto.builder()
                .childName(student.getName())
                .childLevel(student.getLevel() != null ? student.getLevel() : 1)
                .childXp(student.getXp() != null ? student.getXp() : 0)
                .childCoins(student.getCoins() != null ? student.getCoins() : 0)
                .currentStreak(streak)
                .completedLessons((int) completed)
                .totalLessons((int) totalGradeLessons)
                .averageScore(Math.round(avgScore * 10.0) / 10.0)
                .estimatedLearningHours(realHours)
                .weeklyProgress(weekly)
                .recentAchievements(recentAchievements)
                .subjectBreakdown(subjectBreakdown)
                .strengthAreas(strongList)
                .improvementAreas(improveList)
                .build();
    }

    public AdminAnalyticsDto getAdminAnalytics() {
        long totalStudents = studentRepo.count();
        long totalTeachers = teacherRepo.count();
        long totalParents = parentRepo.count();
        long totalCourses = courseRepo.count();
        long totalLessons = lessonRepo.count();
        long totalGames = gameHistoryRepo.count();
        long totalCompleted = progressRepo.countByStatus("COMPLETED");

        List<Student> students = studentRepo.findAll();
        double avgXp = students.stream().mapToInt(s -> s.getXp() != null ? s.getXp() : 0).average().orElse(0.0);

        List<Progress> completedProgress = progressRepo.findByStatus("COMPLETED");
        double avgScore = completedProgress.stream()
                .mapToInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0))
                .average().orElse(0.0);

        Map<String, Long> villageCounts = students.stream()
                .filter(s -> s.getVillage() != null && !s.getVillage().isBlank())
                .collect(Collectors.groupingBy(Student::getVillage, Collectors.counting()));
        List<Map<String, Object>> villageDist = villageCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> Map.<String, Object>of("village", e.getKey(), "students", e.getValue()))
                .toList();

        Map<String, Long> schoolCounts = students.stream()
                .filter(s -> s.getSchool() != null && !s.getSchool().isBlank())
                .collect(Collectors.groupingBy(Student::getSchool, Collectors.counting()));
        List<Map<String, Object>> schoolDist = schoolCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> Map.<String, Object>of("school", e.getKey(), "students", e.getValue()))
                .toList();

        // Real grade distribution from Student.studentClass
        Map<String, Long> gradeCounts = students.stream()
                .collect(Collectors.groupingBy(s -> {
                    Integer g = StudentAccessService.extractGrade(s.getStudentClass());
                    return g != null ? "Class " + g : "Unspecified";
                }, Collectors.counting()));
        List<Map<String, Object>> gradeDist = gradeCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> Map.<String, Object>of("grade", e.getKey(), "count", e.getValue()))
                .toList();

        // Real monthly student registrations from Student.createdAt
        Map<YearMonth, Long> monthCounts = students.stream()
                .filter(s -> s.getCreatedAt() != null)
                .collect(Collectors.groupingBy(s -> YearMonth.from(s.getCreatedAt()), TreeMap::new, Collectors.counting()));
        List<Map<String, Object>> monthlyGrowth = monthCounts.entrySet().stream()
                .map(e -> Map.<String, Object>of("month", e.getKey().toString(), "activeUsers", e.getValue()))
                .toList();

        return AdminAnalyticsDto.builder()
                .totalStudents(totalStudents)
                .totalTeachers(totalTeachers)
                .totalParents(totalParents)
                .totalCourses(totalCourses)
                .totalLessons(totalLessons)
                .totalGamesPlayed(totalGames)
                .totalLessonsCompleted(totalCompleted)
                .averagePlatformXp(Math.round(avgXp))
                .averagePlatformScore(Math.round(avgScore * 10.0) / 10.0)
                .villageDistribution(villageDist)
                .gradeDistribution(gradeDist)
                .monthlyGrowth(monthlyGrowth)
                .topPerformingSchools(schoolDist)
                .build();
    }
}
