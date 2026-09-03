package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AchievementService {

    private final AchievementRepository achievementRepo;
    private final StudentAchievementRepository studentAchievementRepo;
    private final StudentRepository studentRepo;
    private final ProgressRepository progressRepo;
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final NotificationService notificationService;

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

        // Ensure all catalog achievements exist for this student
        for (Achievement a : all) {
            boolean exists = studentList.stream().anyMatch(sa -> sa.getAchievement().getAchievementId().equals(a.getAchievementId()));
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

        long completedLessons = progressRepo.findByStudent_StudentId(student.getStudentId())
                .stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();

        for (StudentAchievement sa : achievements) {
            if (sa.getUnlocked()) continue;
            Achievement a = sa.getAchievement();
            boolean qualifies = false;
            int currentVal = sa.getProgressValue();

            switch (a.getCode()) {
                case "ACH_FIRST_LESSON":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= 1;
                    break;
                case "ACH_10_LESSONS":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= 10;
                    break;
                case "ACH_FIRST_GAME":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= 1;
                    break;
                case "ACH_50_CORRECT":
                    currentVal = Math.min(a.getTargetValue(), currentVal + correctAnswers);
                    qualifies = currentVal >= 50;
                    break;
                case "ACH_PERFECT_SCORE":
                    if (score == 100) {
                        currentVal = 1;
                        qualifies = true;
                    }
                    break;
                case "ACH_XP_500":
                    currentVal = student.getXp();
                    qualifies = student.getXp() >= 500;
                    break;
                case "ACH_XP_1000":
                    currentVal = student.getXp();
                    qualifies = student.getXp() >= 1000;
                    break;
                case "ACH_STREAK_7":
                    qualifies = false; // streak evaluated in streak update
                    break;
                case "ACH_MATH_CHAMP":
                case "ACH_SCIENCE_CHAMP":
                case "ACH_ENGLISH_EXPERT":
                    currentVal = (int) completedLessons;
                    qualifies = completedLessons >= a.getTargetValue();
                    break;
                default:
                    break;
            }

            sa.setProgressValue(currentVal);
            if (qualifies && !sa.getUnlocked()) {
                sa.setUnlocked(true);
                sa.setUnlockedAt(LocalDateTime.now());
                studentAchievementRepo.save(sa);

                // Award XP & Coins
                student.setXp(student.getXp() + a.getXpReward());
                student.setCoins(student.getCoins() + a.getCoinsReward());
                student.setLevel(Math.max(1, student.getXp() / 100 + 1));
                studentRepo.save(student);

                // Award Badge if specified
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
            } else {
                studentAchievementRepo.save(sa);
            }
        }
        return newlyUnlocked;
    }

    private void awardBadge(Student student, String badgeName) {
        if (studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), badgeName)) return;
        badgeRepo.findByBadgeName(badgeName).ifPresent(badge ->
                studentBadgeRepo.save(StudentBadge.builder()
                        .student(student).badge(badge).earnedDate(LocalDate.now()).build())
        );
    }

    private void initDefaultAchievements() {
        achievementRepo.save(Achievement.builder().code("ACH_FIRST_LESSON").title("First Lesson Completed").description("Complete your first lesson on the platform").icon("🌱").category("LESSONS").xpReward(50).coinsReward(20).badgeReward("Beginner").targetValue(1).build());
        achievementRepo.save(Achievement.builder().code("ACH_FIRST_GAME").title("First Game Won").description("Win your first educational mini-game").icon("🎮").category("GAMES").xpReward(50).coinsReward(20).badgeReward("Beginner").targetValue(1).build());
        achievementRepo.save(Achievement.builder().code("ACH_10_LESSONS").title("10 Lessons Completed").description("Complete 10 comprehensive lessons").icon("📚").category("LESSONS").xpReward(150).coinsReward(50).badgeReward("Learning Champion").targetValue(10).build());
        achievementRepo.save(Achievement.builder().code("ACH_50_CORRECT").title("50 Correct Answers").description("Answer 50 questions correctly across all games").icon("🎯").category("QUIZZES").xpReward(200).coinsReward(60).badgeReward("Quiz Master").targetValue(50).build());
        achievementRepo.save(Achievement.builder().code("ACH_PERFECT_SCORE").title("Perfect Score").description("Score a 100% on any quiz or mini-game").icon("💯").category("QUIZZES").xpReward(100).coinsReward(40).badgeReward("Perfect Score").targetValue(1).build());
        achievementRepo.save(Achievement.builder().code("ACH_STREAK_7").title("7 Day Learning Streak").description("Learn for 7 consecutive days").icon("🔥").category("STREAK").xpReward(250).coinsReward(80).badgeReward("Streak Hero").targetValue(7).build());
        achievementRepo.save(Achievement.builder().code("ACH_XP_500").title("XP Achiever").description("Reach 500 total XP points").icon("⚡").category("MASTERY").xpReward(100).coinsReward(30).badgeReward("Quiz Master").targetValue(500).build());
        achievementRepo.save(Achievement.builder().code("ACH_XP_1000").title("XP Legend").description("Reach 1,000 total XP points").icon("👑").category("MASTERY").xpReward(300).coinsReward(100).targetValue(1000).build());
        achievementRepo.save(Achievement.builder().code("ACH_MATH_CHAMP").title("Math Champion").description("Master 5 Mathematics lessons and puzzles").icon("📐").category("MASTERY").xpReward(180).coinsReward(60).targetValue(5).build());
        achievementRepo.save(Achievement.builder().code("ACH_SCIENCE_CHAMP").title("Science Champion").description("Master 5 Science and Nature lessons").icon("🔬").category("MASTERY").xpReward(180).coinsReward(60).targetValue(5).build());
        achievementRepo.save(Achievement.builder().code("ACH_ENGLISH_EXPERT").title("English Expert").description("Master 5 English and Vocabulary lessons").icon("📖").category("MASTERY").xpReward(180).coinsReward(60).targetValue(5).build());
    }
}
