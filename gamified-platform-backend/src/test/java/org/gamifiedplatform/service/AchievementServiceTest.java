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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AchievementServiceTest {

    @Mock
    private AchievementRepository achievementRepo;

    @Mock
    private StudentAchievementRepository studentAchievementRepo;

    @Mock
    private StudentRepository studentRepo;

    @Mock
    private ProgressRepository progressRepo;

    @Mock
    private BadgeRepository badgeRepo;

    @Mock
    private StudentBadgeRepository studentBadgeRepo;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private AchievementService achievementService;

    private Student testStudent;
    private Achievement testAchievement;
    private StudentAchievement studentAchievement;

    @BeforeEach
    void setUp() {
        testStudent = new Student();
        testStudent.setStudentId(1L);
        testStudent.setName("Ananya");
        testStudent.setEmail("ananya@gmail.com");
        testStudent.setXp(50);
        testStudent.setCoins(20);
        testStudent.setLevel(1);

        testAchievement = Achievement.builder()
                .achievementId(1L)
                .code("ACH_FIRST_LESSON")
                .title("First Lesson Completed")
                .description("Complete your first lesson")
                .xpReward(50)
                .coinsReward(20)
                .targetValue(1)
                .build();

        studentAchievement = StudentAchievement.builder()
                .id(1L)
                .student(testStudent)
                .achievement(testAchievement)
                .progressValue(0)
                .unlocked(false)
                .build();
    }

    @Test
    void testEvaluateAndAwardAchievements_UnlocksWhenCriteriaMet() {
        when(achievementRepo.findAll()).thenReturn(List.of(testAchievement));
        when(studentAchievementRepo.findByStudent_StudentId(1L)).thenReturn(new ArrayList<>(List.of(studentAchievement)));

        Progress p = new Progress();
        p.setStatus("COMPLETED");
        when(progressRepo.findByStudent_StudentId(1L)).thenReturn(List.of(p));

        List<String> unlocked = achievementService.evaluateAndAwardAchievements(testStudent, 100, 5, 5);

        assertEquals(1, unlocked.size());
        assertEquals("First Lesson Completed", unlocked.get(0));
        assertEquals(100, testStudent.getXp());
        assertEquals(40, testStudent.getCoins());
        assertTrue(studentAchievement.getUnlocked());
        verify(studentRepo, times(1)).save(testStudent);
    }
}
