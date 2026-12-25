package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.security.access.AccessDeniedException;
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
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final NotificationService notificationService;
    private final RewardLedgerService rewardLedgerService;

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
                .description("Score 80% or higher in at least 5 quizzes this week")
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
        if (amount <= 0) return;
        List<StudentWeeklyChallenge> list = getOrGenerateWeeklyChallenges(student);

        for (StudentWeeklyChallenge sc : list) {
            if (Boolean.TRUE.equals(sc.getCompleted())) continue;
            WeeklyChallenge c = sc.getChallenge();
            if (c == null || c.getChallengeType() == null) continue;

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
            throw new AccessDeniedException("Unauthorized challenge claim");
        }
        if (!Boolean.TRUE.equals(sc.getCompleted())) {
            return ClaimRewardResponseDto.builder().success(false).message("Challenge is not completed yet").build();
        }
        if (Boolean.TRUE.equals(sc.getClaimed())) {
            return ClaimRewardResponseDto.builder().success(false).message("Challenge reward already claimed").build();
        }

        int xp = sc.getChallenge().getXpReward();
        int coins = sc.getChallenge().getCoinsReward();
        String key = "WEEKLY_CHALLENGE:" + sc.getId();
        boolean applied = rewardLedgerService.applyReward(
                student, key, "WEEKLY_CHALLENGE", String.valueOf(sc.getId()), xp, coins,
                "Weekly challenge: " + sc.getChallenge().getTitle()
        );
        if (!applied) {
            return ClaimRewardResponseDto.builder().success(false).message("Challenge reward already claimed").build();
        }

        String badgeAwarded = null;
        String rewardBadgeName = sc.getChallenge().getBadgeReward();
        if (rewardBadgeName != null && !rewardBadgeName.isBlank()) {
            if (!studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), rewardBadgeName)) {
                badgeRepo.findByBadgeName(rewardBadgeName).ifPresent(badge ->
                        studentBadgeRepo.save(StudentBadge.builder()
                                .student(student)
                                .badge(badge)
                                .earnedDate(LocalDate.now())
                                .build())
                );
                badgeAwarded = rewardBadgeName;
            }
        }

        sc.setClaimed(true);
        sc.setClaimedAt(LocalDateTime.now());
        studentChallengeRepo.save(sc);

        notificationService.send(
                student.getEmail(),
                "STUDENT",
                "🎁 Weekly Challenge Reward Claimed!",
                "Claimed +" + xp + " XP and +" + coins + " Coins for '" + sc.getChallenge().getTitle() + "'!",
                "CHALLENGE_CLAIMED",
                "/student/rewards"
        );

        return ClaimRewardResponseDto.builder()
                .success(true)
                .message("Weekly challenge reward claimed!")
                .xpAdded(xp)
                .coinsAdded(coins)
                .totalXp(student.getXp())
                .totalCoins(student.getCoins())
                .newLevel(student.getLevel())
                .badgeAwarded(badgeAwarded)
                .build();
    }
}
