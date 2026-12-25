package org.gamifiedplatform.service;

import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AchievementServiceTest {

    @Mock private AchievementRepository achievementRepo;
    @Mock private StudentAchievementRepository studentAchievementRepo;
    @Mock private ProgressRepository progressRepo;
    @Mock private GameHistoryRepository gameHistoryRepo;
    @Mock private DailyStreakRepository dailyStreakRepo;
    @Mock private BadgeRepository badgeRepo;
    @Mock private StudentBadgeRepository studentBadgeRepo;
    @Mock private NotificationService notificationService;
    @Mock private RewardLedgerService rewardLedgerService;

    @InjectMocks
    private AchievementService achievementService;

    private Student testStudent;

    @BeforeEach
    void setUp() {
        testStudent = Student.builder()
                .studentId(1L).name("Ananya").email("ananya@edu.in")
                .xp(50).coins(20).level(1).build();
    }

    @Test
    void firstLessonAndStreakAndSubjectMastery_EvaluatedAccurately() {
        Achievement firstLesson = Achievement.builder().achievementId(1L).code("ACH_FIRST_LESSON")
                .title("First Lesson").description("Complete 1 lesson").xpReward(50).coinsReward(20).targetValue(1).build();
        Achievement streak7 = Achievement.builder().achievementId(2L).code("ACH_STREAK_7")
                .title("7 Day Streak").description("7 day streak").xpReward(250).coinsReward(80).targetValue(7).build();
        Achievement mathChamp = Achievement.builder().achievementId(3L).code("ACH_MATH_CHAMP")
                .title("Math Champ").description("2 math lessons").xpReward(180).coinsReward(60).targetValue(2).build();

        StudentAchievement sa1 = StudentAchievement.builder().id(1L).student(testStudent).achievement(firstLesson).progressValue(0).unlocked(false).build();
        StudentAchievement sa2 = StudentAchievement.builder().id(2L).student(testStudent).achievement(streak7).progressValue(0).unlocked(false).build();
        StudentAchievement sa3 = StudentAchievement.builder().id(3L).student(testStudent).achievement(mathChamp).progressValue(0).unlocked(false).build();

        Course science = Course.builder().courseId(1L).title("Science").build();
        Lesson scienceLesson = Lesson.builder().lessonId(10L).title("Plants").course(science).build();
        Progress p = Progress.builder().student(testStudent).lesson(scienceLesson).status("COMPLETED").bestScore(90).build();

        when(achievementRepo.findAll()).thenReturn(List.of(firstLesson, streak7, mathChamp));
        when(studentAchievementRepo.findByStudent_StudentId(1L)).thenReturn(new ArrayList<>(List.of(sa1, sa2, sa3)));
        when(progressRepo.findByStudent_StudentId(1L)).thenReturn(List.of(p));
        when(gameHistoryRepo.countByStudent_StudentId(1L)).thenReturn(1L);
        when(dailyStreakRepo.findByStudent_StudentId(1L)).thenReturn(Optional.of(DailyStreak.builder().currentStreak(7).longestStreak(7).build()));
        when(rewardLedgerService.applyReward(any(), anyString(), eq("ACHIEVEMENT"), anyString(), anyInt(), anyInt(), anyString())).thenReturn(true);

        List<String> unlocked = achievementService.evaluateAndAwardAchievements(testStudent, 90, 5, 4);

        assertTrue(unlocked.contains("First Lesson"));
        assertTrue(unlocked.contains("7 Day Streak"));
        assertFalse(unlocked.contains("Math Champ")); // Science lesson must NOT count as Math!
        assertTrue(sa1.getUnlocked());
        assertTrue(sa2.getUnlocked());
        assertFalse(sa3.getUnlocked());
        assertEquals(0, sa3.getProgressValue());
    }
}
