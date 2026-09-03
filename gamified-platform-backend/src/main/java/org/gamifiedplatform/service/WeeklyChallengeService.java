package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentWeeklyChallenge;
import org.gamifiedplatform.entity.WeeklyChallenge;
import org.gamifiedplatform.repository.StudentRepository;
import org.gamifiedplatform.repository.StudentWeeklyChallengeRepository;
import org.gamifiedplatform.repository.WeeklyChallengeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WeeklyChallengeService {

    private final WeeklyChallengeRepository challengeRepo;
    private final StudentWeeklyChallengeRepository studentChallengeRepo;
    private final StudentRepository studentRepo;
    private final NotificationService notificationService;

    @Transactional
    public List<StudentWeeklyChallenge> getOrGenerateWeeklyChallenges(Student student) {
        LocalDate startOfWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<StudentWeeklyChallenge> list = studentChallengeRepo.findByStudent_StudentIdAndWeekStartDate(student.getStudentId(), startOfWeek);

        if (!list.isEmpty()) {
            return list;
        }

        List<WeeklyChallenge> all = challengeRepo.findAll();
        if (all.isEmpty()) {
            initDefaultWeeklyChallenges();
            all = challengeRepo.findAll();
        }

        List<StudentWeeklyChallenge> created = new ArrayList<>();
        for (WeeklyChallenge c : all) {
            StudentWeeklyChallenge sc = StudentWeeklyChallenge.builder()
                    .student(student)
                    .challenge(c)
                    .weekStartDate(startOfWeek)
                    .currentCount(0)
                    .completed(false)
                    .claimed(false)
                    .build();
            created.add(studentChallengeRepo.save(sc));
        }
        return created;
    }

    private void initDefaultWeeklyChallenges() {
        challengeRepo.save(WeeklyChallenge.builder()
                .challengeCode("WC_LESSONS_10")
                .title("Complete 10 Lessons")
                .description("Finish 10 lessons across any subjects this week")
                .icon("📚")
                .challengeType("COMPLETE_LESSONS")
                .targetCount(10)
                .xpReward(200)
                .coinsReward(50)
                .badgeReward("Learning Champion")
                .build());

        challengeRepo.save(WeeklyChallenge.builder()
                .challengeCode("WC_GAMES_20")
                .title("Win 20 Games")
                .description("Successfully complete 20 educational mini-games")
                .icon("🏆")
                .challengeType("WIN_GAMES")
                .targetCount(20)
                .xpReward(250)
                .coinsReward(60)
                .badgeReward("Quiz Master")
                .build());

        challengeRepo.save(WeeklyChallenge.builder()
                .challengeCode("WC_SCORE_80")
                .title("Score Above 80%")
                .description("Score 80% or higher in at least 5 different quizzes")
                .icon("🎯")
                .challengeType("HIGH_SCORE")
                .targetCount(5)
                .xpReward(300)
                .coinsReward(75)
                .badgeReward("Perfect Score")
                .build());
    }

    @Transactional
    public void trackEvent(Student student, String eventType, int amount) {
        LocalDate startOfWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<StudentWeeklyChallenge> list = getOrGenerateWeeklyChallenges(student);

        for (StudentWeeklyChallenge sc : list) {
            if (sc.getCompleted()) continue;
            WeeklyChallenge c = sc.getChallenge();

            if (c.getChallengeType().equalsIgnoreCase(eventType)) {
                sc.setCurrentCount(sc.getCurrentCount() + amount);
                if (sc.getCurrentCount() >= c.getTargetCount()) {
                    sc.setCurrentCount(c.getTargetCount());
                    sc.setCompleted(true);
                    notificationService.send(
                            student.getEmail(),
                            "STUDENT",
                            "🌟 Weekly Challenge Completed!",
                            "You conquered '" + c.getTitle() + "'! Claim your XP, coins, and badge bonus!",
                            "CHALLENGE_COMPLETED",
                            "/student/rewards"
                    );
                }
                studentChallengeRepo.save(sc);
            }
        }
    }

    @Transactional
    public ClaimRewardResponseDto claimChallenge(Student student, Long studentChallengeId) {
        StudentWeeklyChallenge sc = studentChallengeRepo.findById(studentChallengeId)
                .orElseThrow(() -> new RuntimeException("Weekly challenge not found"));

        if (!sc.getStudent().getStudentId().equals(student.getStudentId())) {
            throw new RuntimeException("Unauthorized claim");
        }

        if (!sc.getCompleted()) {
            return ClaimRewardResponseDto.builder().success(false).message("Challenge is not completed yet").build();
        }

        if (sc.getClaimed()) {
            return ClaimRewardResponseDto.builder().success(false).message("Challenge reward already claimed").build();
        }

        int xp = sc.getChallenge().getXpReward();
        int coins = sc.getChallenge().getCoinsReward();

        student.setXp(student.getXp() + xp);
        student.setCoins(student.getCoins() + coins);
        student.setLevel(Math.max(1, student.getXp() / 100 + 1));
        studentRepo.save(student);

        sc.setClaimed(true);
        sc.setClaimedAt(LocalDateTime.now());
        studentChallengeRepo.save(sc);

        return ClaimRewardResponseDto.builder()
                .success(true)
                .message("Weekly challenge reward claimed!")
                .xpAdded(xp)
                .coinsAdded(coins)
                .totalXp(student.getXp())
                .totalCoins(student.getCoins())
                .newLevel(student.getLevel())
                .badgeAwarded(sc.getChallenge().getBadgeReward())
                .build();
    }
}
