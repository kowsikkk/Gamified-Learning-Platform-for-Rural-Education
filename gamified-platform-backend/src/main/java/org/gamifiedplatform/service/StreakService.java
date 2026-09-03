package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.DailyStreak;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.DailyStreakRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class StreakService {

    private final DailyStreakRepository streakRepo;
    private final StudentRepository studentRepo;
    private final NotificationService notificationService;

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
                // Consecutive day!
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
                // Streak broken, reset
                streak.setCurrentStreak(1);
                streak.setLastActivityDate(today);
            }
            // If daysDiff == 0, already active today, no change
        }

        student.setLastActiveDate(today);
        studentRepo.save(student);
        return streakRepo.save(streak);
    }

    public DailyStreak getStreak(Long studentId) {
        return streakRepo.findByStudent_StudentId(studentId)
                .orElse(DailyStreak.builder().currentStreak(1).longestStreak(1).build());
    }

    @Transactional
    public ClaimRewardResponseDto claimStreakBonus(Student student) {
        LocalDate today = LocalDate.now();
        DailyStreak streak = streakRepo.findByStudent_StudentId(student.getStudentId())
                .orElseThrow(() -> new RuntimeException("Streak not found"));

        if (streak.getLastBonusClaimedDate() != null && streak.getLastBonusClaimedDate().equals(today)) {
            return ClaimRewardResponseDto.builder()
                    .success(false)
                    .message("Daily streak bonus already claimed for today")
                    .totalXp(student.getXp())
                    .totalCoins(student.getCoins())
                    .newLevel(student.getLevel())
                    .build();
        }

        int xpBonus = 10;
        int coinsBonus = 5;
        String badgeAwarded = null;

        int current = streak.getCurrentStreak();
        if (current >= 30) {
            xpBonus = 100;
            coinsBonus = 50;
            badgeAwarded = "Streak Hero";
        } else if (current >= 7) {
            xpBonus = 50;
            coinsBonus = 25;
            badgeAwarded = "Streak Hero";
        } else if (current >= 3) {
            xpBonus = 20;
            coinsBonus = 10;
        }

        student.setXp(student.getXp() + xpBonus);
        student.setCoins(student.getCoins() + coinsBonus);
        student.setLevel(Math.max(1, student.getXp() / 100 + 1));
        studentRepo.save(student);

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
}
