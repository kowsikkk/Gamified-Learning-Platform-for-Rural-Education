package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MissionAndWeeklyChallengeTest {

    @Mock private DailyMissionRepository missionRepo;
    @Mock private StudentDailyMissionRepository studentMissionRepo;
    @Mock private WeeklyChallengeRepository challengeRepo;
    @Mock private StudentWeeklyChallengeRepository studentChallengeRepo;
    @Mock private BadgeRepository badgeRepo;
    @Mock private StudentBadgeRepository studentBadgeRepo;
    @Mock private NotificationService notificationService;
    @Mock private RewardLedgerService rewardLedgerService;

    @InjectMocks private MissionService missionService;
    @InjectMocks private WeeklyChallengeService weeklyChallengeService;

    @Test
    void mathMission_OnlyTracksMathLessonsNotScience() {
        Student s = Student.builder().studentId(1L).email("s@edu.in").xp(0).coins(0).level(1).build();
        DailyMission mathMission = DailyMission.builder().missionId(4L).missionType("MATH_LESSON")
                .title("Math Master").targetCount(1).xpReward(35).coinsReward(15).build();
        StudentDailyMission sm = StudentDailyMission.builder().id(10L).student(s).mission(mathMission)
                .missionDate(LocalDate.now()).currentCount(0).completed(false).claimed(false).build();

        when(studentMissionRepo.findByStudent_StudentIdAndMissionDate(eq(1L), any())).thenReturn(List.of(sm));

        Lesson scienceLesson = Lesson.builder().lessonId(1L).title("Photosynthesis")
                .course(Course.builder().title("Science").build()).build();
        missionService.trackEvent(s, "COMPLETE_LESSON", 1, scienceLesson);
        assertEquals(0, sm.getCurrentCount());
        assertFalse(sm.getCompleted());

        Lesson mathLesson = Lesson.builder().lessonId(2L).title("Basic Fractions")
                .course(Course.builder().title("Mathematics").build()).build();
        missionService.trackEvent(s, "COMPLETE_LESSON", 1, mathLesson);
        assertEquals(1, sm.getCurrentCount());
        assertTrue(sm.getCompleted());
    }

    @Test
    void weeklyChallenge_PersistsBadgeOnClaim() {
        Student s = Student.builder().studentId(1L).email("s@edu.in").xp(0).coins(0).level(1).build();
        WeeklyChallenge wc = WeeklyChallenge.builder().challengeId(3L).challengeType("HIGH_SCORE")
                .title("Score Above 80%").targetCount(1).xpReward(300).coinsReward(75).badgeReward("Perfect Score").build();
        StudentWeeklyChallenge sc = StudentWeeklyChallenge.builder().id(20L).student(s).challenge(wc)
                .currentCount(1).completed(true).claimed(false).build();
        Badge badge = Badge.builder().badgeId(2L).badgeName("Perfect Score").build();

        when(studentChallengeRepo.findById(20L)).thenReturn(Optional.of(sc));
        when(rewardLedgerService.applyReward(eq(s), eq("WEEKLY_CHALLENGE:20"), eq("WEEKLY_CHALLENGE"), eq("20"), eq(300), eq(75), anyString()))
                .thenReturn(true);
        when(studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(1L, "Perfect Score")).thenReturn(false);
        when(badgeRepo.findByBadgeName("Perfect Score")).thenReturn(Optional.of(badge));

        ClaimRewardResponseDto res = weeklyChallengeService.claimChallenge(s, 20L);

        assertTrue(res.isSuccess());
        assertEquals("Perfect Score", res.getBadgeAwarded());
        verify(studentBadgeRepo, times(1)).save(any(StudentBadge.class));
        assertTrue(sc.getClaimed());
    }
}
