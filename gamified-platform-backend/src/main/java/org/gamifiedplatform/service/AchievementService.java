package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AchievementService {

    private final AchievementRepository achievementRepo;
    private final StudentAchievementRepository studentAchievementRepo;
    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final DailyStreakRepository dailyStreakRepo;
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final NotificationService notificationService;
    private final RewardLedgerService rewardLedgerService;

    public List<Achievement> getAllAchievements() {
        List<Achievement> list = achievementRepo.findAll();
        if (list.isEmpty()) {
            initDefaultAchievements();
            list = achievementRepo.findAll();
        }
        return list;
    }

    public List<StudentAchievement> getStudentAchievements(Student student) {
        List<Achievement> all = getAllAchievements();
        List<StudentAchievement> studentList = studentAchievementRepo.findByStudent_StudentId(student.getStudentId());

        for (Achievement a : all) {
            boolean exists = studentList.stream()
                    .anyMatch(sa -> sa.getAchievement().getAchievementId().equals(a.getAchievementId()));
            if (!exists) {
                StudentAchievement sa = StudentAchievement.builder()
                        .student(student)
                        .achievement(a)
                        .progressValue(0)
                        .unlocked(false)
                        .build();
                studentList.add(studentAchievementRepo.save(sa));
            }
        }
        return studentList;
    }

    @Transactional
    public List<String> evaluateAndAwardAchievements(Student student, int score, int totalQuestions, int correctAnswers) {
        List<String> newlyUnlocked = new ArrayList<>();
        List<StudentAchievement> achievements = getStudentAchievements(student);

        List<Progress> progressList = progressRepo.findByStudent_StudentId(student.getStudentId());
        List<Progress> completedList = progressList.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()) && p.getLesson() != null)
                .toList();

        // Deduplicate by lessonId so duplicate rows never inflate milestone counts
        Map<Long, Progress> uniqueCompleted = new LinkedHashMap<>();
        for (Progress p : completedList) {
            uniqueCompleted.put(p.getLesson().getLessonId(), p);
        }

        long completedLessons = uniqueCompleted.size();
        long mathCompleted = countBySubject(uniqueCompleted.values(), "math", "algebra", "geometry", "fraction", "arithmetic", "கணித");
        long scienceCompleted = countBySubject(uniqueCompleted.values(), "science", "biology", "physics", "chemistry", "plant", "nature", "அறிவியல்");
        long englishCompleted = countBySubject(uniqueCompleted.values(), "english", "grammar", "vocabulary", "reading", "ஆங்கில");

        long gamesPlayed = gameHistoryRepo.countByStudent_StudentId(student.getStudentId());

        // Non-farmable correct answer total: sum best correct answers derived per unique completed lesson
        int uniqueCorrectTotal = uniqueCompleted.values().stream()
                .mapToInt(p -> {
                    int best = p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0);
                    int qCount = (p.getLesson().getQuizzes() != null && !p.getLesson().getQuizzes().isEmpty())
                            ? p.getLesson().getQuizzes().size() : 0;
                    return qCount > 0 ? Math.round((best * qCount) / 100.0f) : 0;
                })
                .sum();

        int longestStreak = dailyStreakRepo.findByStudent_StudentId(student.getStudentId())
                .map(ds -> Math.max(
                        ds.getLongestStreak() != null ? ds.getLongestStreak() : 0,
                        ds.getCurrentStreak() != null ? ds.getCurrentStreak() : 0))
                .orElse(0);

        int studentXp = student.getXp() != null ? student.getXp() : 0;

        for (StudentAchievement sa : achievements) {
            if (Boolean.TRUE.equals(sa.getUnlocked())) continue;
            Achievement a = sa.getAchievement();
            int target = a.getTargetValue() != null ? a.getTargetValue() : 1;
            boolean qualifies = false;
            int currentVal = sa.getProgressValue() != null ? sa.getProgressValue() : 0;

            switch (a.getCode()) {
                case "ACH_FIRST_LESSON":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= target;
                    break;
                case "ACH_10_LESSONS":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= target;
                    break;
                case "ACH_FIRST_GAME":
                    currentVal = (int) gamesPlayed;
                    qualifies = gamesPlayed >= target;
                    break;
                case "ACH_50_CORRECT":
                    currentVal = Math.max(currentVal, Math.min(target, uniqueCorrectTotal));
                    qualifies = currentVal >= target;
                    break;
                case "ACH_PERFECT_SCORE":
                    if (score == 100) {
                        currentVal = 1;
                        qualifies = true;
                    }
                    break;
                case "ACH_XP_500":
                    currentVal = studentXp;
                    qualifies = studentXp >= target;
                    break;
                case "ACH_XP_1000":
                    currentVal = studentXp;
                    qualifies = studentXp >= target;
                    break;
                case "ACH_STREAK_7":
                    currentVal = longestStreak;
                    qualifies = longestStreak >= target;
                    break;
                case "ACH_MATH_CHAMP":
                    currentVal = (int) mathCompleted;
                    qualifies = mathCompleted >= target;
                    break;
                case "ACH_SCIENCE_CHAMP":
                    currentVal = (int) scienceCompleted;
                    qualifies = scienceCompleted >= target;
                    break;
                case "ACH_ENGLISH_EXPERT":
                    currentVal = (int) englishCompleted;
                    qualifies = englishCompleted >= target;
                    break;
                default:
                    break;
            }

            sa.setProgressValue(currentVal);
            if (qualifies && !Boolean.TRUE.equals(sa.getUnlocked())) {
                String key = "ACHIEVEMENT:" + student.getStudentId() + ":" + a.getCode();
                boolean applied = rewardLedgerService.applyReward(
                        student,
                        key,
                        "ACHIEVEMENT",
                        a.getCode(),
                        a.getXpReward() != null ? a.getXpReward() : 0,
                        a.getCoinsReward() != null ? a.getCoinsReward() : 0,
                        "Achievement unlocked: " + a.getTitle()
                );

                sa.setUnlocked(true);
                sa.setUnlockedAt(LocalDateTime.now());
                studentAchievementRepo.save(sa);

                if (applied) {
                    if (a.getBadgeReward() != null && !a.getBadgeReward().isBlank()) {
                        awardBadge(student, a.getBadgeReward());
                    }
                    newlyUnlocked.add(a.getTitle());
                    notificationService.send(
                            student.getEmail(),
                            "STUDENT",
                            "🏆 Achievement Unlocked: " + a.getTitle() + "!",
                            a.getDescription() + " (+" + a.getXpReward() + " XP, +" + a.getCoinsReward() + " Coins)",
                            "ACHIEVEMENT",
                            "/student/rewards"
                    );
                }
            } else {
                studentAchievementRepo.save(sa);
            }
        }
        return newlyUnlocked;
    }

    private long countBySubject(Collection<Progress> items, String... keywords) {
        return items.stream().filter(p -> {
            Lesson l = p.getLesson();
            if (l == null) return false;
            String courseTitle = (l.getCourse() != null && l.getCourse().getTitle() != null)
                    ? l.getCourse().getTitle().toLowerCase(Locale.ROOT) : "";
            String lessonTitle = l.getTitle() != null ? l.getTitle().toLowerCase(Locale.ROOT) : "";
            String combined = courseTitle + " " + lessonTitle;
            for (String kw : keywords) {
                if (combined.contains(kw)) return true;
            }
            return false;
        }).count();
    }

    private void awardBadge(Student student, String badgeName) {
        if (studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), badgeName)) return;
        badgeRepo.findByBadgeName(badgeName).ifPresent(badge ->
                studentBadgeRepo.save(StudentBadge.builder()
                        .student(student).badge(badge).earnedDate(LocalDate.now()).build())
        );
    }

    private void initDefaultAchievements() {
        achievementRepo.save(Achievement.builder().code("ACH_FIRST_LESSON").title("First Lesson Completed").description("Complete your first lesson on the platform").icon("🌱").category("LESSONS").xpReward(50).coinsReward(20).badgeReward("Beginner").targetValue(1).metricType("LESSONS_COUNT").build());
        achievementRepo.save(Achievement.builder().code("ACH_FIRST_GAME").title("First Game Won").description("Win your first educational mini-game").icon("🎮").category("GAMES").xpReward(50).coinsReward(20).badgeReward("Beginner").targetValue(1).metricType("GAMES_COUNT").build());
        achievementRepo.save(Achievement.builder().code("ACH_10_LESSONS").title("10 Lessons Completed").description("Complete 10 comprehensive lessons").icon("📚").category("LESSONS").xpReward(150).coinsReward(50).badgeReward("Learning Champion").targetValue(10).metricType("LESSONS_COUNT").build());
        achievementRepo.save(Achievement.builder().code("ACH_50_CORRECT").title("50 Correct Answers").description("Master 50 unique questions correctly across lessons").icon("🎯").category("QUIZZES").xpReward(200).coinsReward(60).badgeReward("Quiz Master").targetValue(50).metricType("CORRECT_ANSWERS").build());
        achievementRepo.save(Achievement.builder().code("ACH_PERFECT_SCORE").title("Perfect Score").description("Score a 100% on any quiz or mini-game").icon("💯").category("QUIZZES").xpReward(100).coinsReward(40).badgeReward("Perfect Score").targetValue(1).metricType("PERFECT_SCORE").build());
        achievementRepo.save(Achievement.builder().code("ACH_STREAK_7").title("7 Day Learning Streak").description("Learn for 7 consecutive days").icon("🔥").category("STREAK").xpReward(250).coinsReward(80).badgeReward("Streak Hero").targetValue(7).metricType("STREAK_DAYS").build());
        achievementRepo.save(Achievement.builder().code("ACH_XP_500").title("XP Achiever").description("Reach 500 total XP points").icon("⚡").category("MASTERY").xpReward(100).coinsReward(30).badgeReward("Quiz Master").targetValue(500).metricType("TOTAL_XP").build());
        achievementRepo.save(Achievement.builder().code("ACH_XP_1000").title("XP Legend").description("Reach 1,000 total XP points").icon("👑").category("MASTERY").xpReward(300).coinsReward(100).targetValue(1000).metricType("TOTAL_XP").build());
        achievementRepo.save(Achievement.builder().code("ACH_MATH_CHAMP").title("Math Champion").description("Master 5 Mathematics lessons and puzzles").icon("📐").category("MASTERY").xpReward(180).coinsReward(60).badgeReward("Quiz Master").targetValue(5).metricType("SUBJECT_MATH").build());
        achievementRepo.save(Achievement.builder().code("ACH_SCIENCE_CHAMP").title("Science Champion").description("Master 5 Science and Nature lessons").icon("🔬").category("MASTERY").xpReward(180).coinsReward(60).badgeReward("Learning Champion").targetValue(5).metricType("SUBJECT_SCIENCE").build());
        achievementRepo.save(Achievement.builder().code("ACH_ENGLISH_EXPERT").title("English Expert").description("Master 5 English and Vocabulary lessons").icon("📖").category("MASTERY").xpReward(180).coinsReward(60).badgeReward("Quiz Master").targetValue(5).metricType("SUBJECT_ENGLISH").build());
    }
}
