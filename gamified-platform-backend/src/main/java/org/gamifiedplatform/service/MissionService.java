package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.DailyMission;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentDailyMission;
import org.gamifiedplatform.repository.DailyMissionRepository;
import org.gamifiedplatform.repository.StudentDailyMissionRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MissionService {

    private final DailyMissionRepository missionRepo;
    private final StudentDailyMissionRepository studentMissionRepo;
    private final StudentRepository studentRepo;
    private final NotificationService notificationService;

    @Transactional
    public List<StudentDailyMission> getOrGenerateDailyMissions(Student student) {
        LocalDate today = LocalDate.now();
        List<StudentDailyMission> studentMissions = studentMissionRepo.findByStudent_StudentIdAndMissionDate(student.getStudentId(), today);

        if (!studentMissions.isEmpty()) {
            return studentMissions;
        }

        List<DailyMission> allCatalog = missionRepo.findAll();
        if (allCatalog.isEmpty()) {
            initDefaultMissions();
            allCatalog = missionRepo.findAll();
        }

        List<StudentDailyMission> created = new ArrayList<>();
        // Assign first 3-4 missions
        for (DailyMission m : allCatalog) {
            StudentDailyMission sm = StudentDailyMission.builder()
                    .student(student)
                    .mission(m)
                    .missionDate(today)
                    .currentCount(0)
                    .completed(false)
                    .claimed(false)
                    .build();
            created.add(studentMissionRepo.save(sm));
        }
        return created;
    }

    private void initDefaultMissions() {
        missionRepo.save(DailyMission.builder()
                .missionCode("DM_LESSON_1")
                .title("Complete 1 Lesson")
                .description("Finish any 1 interactive lesson today")
                .icon("📖")
                .missionType("COMPLETE_LESSON")
                .targetCount(1)
                .xpReward(30)
                .coinsReward(10)
                .build());

        missionRepo.save(DailyMission.builder()
                .missionCode("DM_GAMES_2")
                .title("Solve 2 Games")
                .description("Play and complete 2 educational games")
                .icon("🎮")
                .missionType("WIN_GAMES")
                .targetCount(2)
                .xpReward(40)
                .coinsReward(15)
                .build());

        missionRepo.save(DailyMission.builder()
                .missionCode("DM_EARN_XP")
                .title("Earn 100 XP")
                .description("Earn at least 100 XP through quizzes and games today")
                .icon("⚡")
                .missionType("EARN_XP")
                .targetCount(100)
                .xpReward(50)
                .coinsReward(20)
                .build());

        missionRepo.save(DailyMission.builder()
                .missionCode("DM_MATH_LESSON")
                .title("Math Master")
                .description("Complete 1 Math or Science challenge")
                .icon("🧮")
                .missionType("MATH_LESSON")
                .targetCount(1)
                .xpReward(35)
                .coinsReward(15)
                .build());
    }

    @Transactional
    public void trackEvent(Student student, String eventType, int amount) {
        LocalDate today = LocalDate.now();
        List<StudentDailyMission> missions = getOrGenerateDailyMissions(student);

        for (StudentDailyMission sm : missions) {
            if (sm.getCompleted()) continue;
            DailyMission m = sm.getMission();

            if (m.getMissionType().equalsIgnoreCase(eventType) ||
                (eventType.equals("COMPLETE_LESSON") && m.getMissionType().equals("MATH_LESSON"))) {
                sm.setCurrentCount(sm.getCurrentCount() + amount);
                if (sm.getCurrentCount() >= m.getTargetCount()) {
                    sm.setCurrentCount(m.getTargetCount());
                    sm.setCompleted(true);
                    notificationService.send(
                            student.getEmail(),
                            "STUDENT",
                            "🎯 Daily Mission Completed!",
                            "You completed '" + m.getTitle() + "'. Claim your rewards in Rewards tab!",
                            "MISSION_COMPLETED",
                            "/student/rewards"
                    );
                }
                studentMissionRepo.save(sm);
            }
        }
    }

    @Transactional
    public ClaimRewardResponseDto claimMission(Student student, Long studentMissionId) {
        StudentDailyMission sm = studentMissionRepo.findById(studentMissionId)
                .orElseThrow(() -> new RuntimeException("Mission not found"));

        if (!sm.getStudent().getStudentId().equals(student.getStudentId())) {
            throw new RuntimeException("Unauthorized mission claim");
        }

        if (!sm.getCompleted()) {
            return ClaimRewardResponseDto.builder()
                    .success(false)
                    .message("Mission is not completed yet")
                    .build();
        }

        if (sm.getClaimed()) {
            return ClaimRewardResponseDto.builder()
                    .success(false)
                    .message("Mission reward already claimed")
                    .build();
        }

        int xp = sm.getMission().getXpReward();
        int coins = sm.getMission().getCoinsReward();

        student.setXp(student.getXp() + xp);
        student.setCoins(student.getCoins() + coins);
        student.setLevel(Math.max(1, student.getXp() / 100 + 1));
        studentRepo.save(student);

        sm.setClaimed(true);
        sm.setClaimedAt(LocalDateTime.now());
        studentMissionRepo.save(sm);

        notificationService.send(
                student.getEmail(),
                "STUDENT",
                "🎁 Mission Reward Claimed!",
                "Claimed +" + xp + " XP and +" + coins + " Coins for completing '" + sm.getMission().getTitle() + "'!",
                "MISSION_CLAIMED",
                "/student/rewards"
        );

        return ClaimRewardResponseDto.builder()
                .success(true)
                .message("Reward claimed successfully!")
                .xpAdded(xp)
                .coinsAdded(coins)
                .totalXp(student.getXp())
                .totalCoins(student.getCoins())
                .newLevel(student.getLevel())
                .build();
    }
}
