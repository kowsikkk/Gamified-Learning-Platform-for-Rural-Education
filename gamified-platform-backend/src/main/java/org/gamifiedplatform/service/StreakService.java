package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class StreakService {

    private final DailyStreakRepository streakRepo;
    private final StudentRepository studentRepo;
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final NotificationService notificationService;
    private final RewardLedgerService rewardLedgerService;

    @Transactional
    public DailyStreak checkAndUpdateStreak(Student student) {
        LocalDate today = LocalDate.now();
        DailyStreak streak = streakRepo.findByStudent_StudentId(student.getStudentId())
                .orElseGet(() -> DailyStreak.builder()
                        .student(student)
                        .currentStreak(0)
                        .longestStreak(0)
                        .lastActivityDate(null)
                        .build());

        if (streak.getLastActivityDate() == null) {
            streak.setCurrentStreak(1);
            streak.setLongestStreak(1);
            streak.setLastActivityDate(today);
        } else {
            long daysDiff = ChronoUnit.DAYS.between(streak.getLastActivityDate(), today);
            if (daysDiff == 1) {
                streak.setCurrentStreak(streak.getCurrentStreak() + 1);
                if (streak.getCurrentStreak() > streak.getLongestStreak()) {
                    streak.setLongestStreak(streak.getCurrentStreak());
                }
                streak.setLastActivityDate(today);
                notificationService.send(
                        student.getEmail(),
                        "STUDENT",
                        "🔥 Streak Maintained!",
                        "You are on a " + streak.getCurrentStreak() + "-day learning streak! Keep going!",
                        "STREAK",
                        "/student/rewards"
                );
            } else if (daysDiff > 1) {
                streak.setCurrentStreak(1);
                streak.setLastActivityDate(today);
            }
        }

        if (streak.getCurrentStreak() >= 7) {
            awardStreakBadge(student);
        }

        student.setLastActiveDate(today);
        studentRepo.save(student);
        return streakRepo.save(streak);
    }

    public DailyStreak getStreak(Long studentId) {
        return streakRepo.findByStudent_StudentId(studentId)
                .orElse(DailyStreak.builder().currentStreak(0).longestStreak(0).build());
    }

    @Transactional
    public ClaimRewardResponseDto claimStreakBonus(Student student) {
        LocalDate today = LocalDate.now();
        DailyStreak streak = streakRepo.findByStudent_StudentId(student.getStudentId())
                .orElseGet(() -> checkAndUpdateStreak(student));

        if (streak.getLastBonusClaimedDate() != null && streak.getLastBonusClaimedDate().equals(today)) {
            return ClaimRewardResponseDto.builder()
                    .success(false)
                    .message("Daily streak bonus already claimed for today")
                    .totalXp(student.getXp())
                    .totalCoins(student.getCoins())
                    .newLevel(student.getLevel())
                    .build();
        }

        int current = streak.getCurrentStreak() != null ? streak.getCurrentStreak() : 1;
        int xpBonus = 10;
        int coinsBonus = 5;
        String badgeAwarded = null;

        if (current >= 30) {
            xpBonus = 100;
            coinsBonus = 50;
            if (awardStreakBadge(student)) badgeAwarded = "Streak Hero";
        } else if (current >= 7) {
            xpBonus = 50;
            coinsBonus = 25;
            if (awardStreakBadge(student)) badgeAwarded = "Streak Hero";
        } else if (current >= 3) {
            xpBonus = 20;
            coinsBonus = 10;
        }

        String idempotencyKey = "STREAK:" + student.getStudentId() + ":" + today;
        boolean applied = rewardLedgerService.applyReward(
                student,
                idempotencyKey,
                "STREAK",
                today.toString(),
                xpBonus,
                coinsBonus,
                "Daily streak bonus (" + current + " days)"
        );
        if (!applied) {
            return ClaimRewardResponseDto.builder()
                    .success(false)
                    .message("Daily streak bonus already claimed for today")
                    .totalXp(student.getXp())
                    .totalCoins(student.getCoins())
                    .newLevel(student.getLevel())
                    .build();
        }

        streak.setLastBonusClaimedDate(today);
        streakRepo.save(streak);

        notificationService.send(
                student.getEmail(),
                "STUDENT",
                "🎁 Streak Bonus Claimed!",
                "You claimed +" + xpBonus + " XP and +" + coinsBonus + " Coins for your " + current + "-day streak!",
                "STREAK_BONUS",
                "/student/rewards"
        );

        return ClaimRewardResponseDto.builder()
                .success(true)
                .message("Streak bonus claimed successfully!")
                .xpAdded(xpBonus)
                .coinsAdded(coinsBonus)
                .totalXp(student.getXp())
                .totalCoins(student.getCoins())
                .newLevel(student.getLevel())
                .badgeAwarded(badgeAwarded)
                .build();
    }

    private boolean awardStreakBadge(Student student) {
        if (studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), "Streak Hero")) {
            return false;
        }
        return badgeRepo.findByBadgeName("Streak Hero").map(badge -> {
            studentBadgeRepo.save(StudentBadge.builder()
                    .student(student)
                    .badge(badge)
                    .earnedDate(LocalDate.now())
                    .build());
            notificationService.send(
                    student.getEmail(),
                    "STUDENT",
                    "🏅 Badge Earned: Streak Hero!",
                    "You maintained a 7-day learning streak!",
                    "BADGE_EARNED",
                    "/student/rewards"
            );
            return true;
        }).orElse(false);
    }
}
