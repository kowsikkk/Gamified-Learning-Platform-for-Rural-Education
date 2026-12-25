package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StreakServiceTest {

    @Mock private DailyStreakRepository streakRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private BadgeRepository badgeRepository;
    @Mock private StudentBadgeRepository studentBadgeRepository;
    @Mock private NotificationService notificationService;
    @Mock private RewardLedgerService rewardLedgerService;

    @InjectMocks
    private StreakService streakService;

    private Student testStudent;
    private DailyStreak testStreak;

    @BeforeEach
    void setUp() {
        testStudent = Student.builder()
                .studentId(1L).name("Ravi Kumar").email("ravi@edu.in")
                .xp(100).coins(50).level(2).build();

        testStreak = DailyStreak.builder()
                .id(1L).student(testStudent).currentStreak(6).longestStreak(6)
                .lastActivityDate(LocalDate.now().minusDays(1))
                .lastBonusClaimedDate(LocalDate.now().minusDays(1))
                .build();
    }

    @Test
    void checkAndUpdateStreak_AwardsStreakHeroBadgeAtDay7() {
        Badge badge = Badge.builder().badgeId(5L).badgeName("Streak Hero").build();
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(streakRepository.save(any(DailyStreak.class))).thenAnswer(i -> i.getArgument(0));
        when(studentBadgeRepository.existsByStudent_StudentIdAndBadge_BadgeName(1L, "Streak Hero")).thenReturn(false);
        when(badgeRepository.findByBadgeName("Streak Hero")).thenReturn(Optional.of(badge));

        DailyStreak updated = streakService.checkAndUpdateStreak(testStudent);

        assertEquals(7, updated.getCurrentStreak());
        assertEquals(7, updated.getLongestStreak());
        verify(studentBadgeRepository, times(1)).save(any(StudentBadge.class));
    }

    @Test
    void checkAndUpdateStreak_ResetsAfterInactivity() {
        testStreak.setLastActivityDate(LocalDate.now().minusDays(3));
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(streakRepository.save(any(DailyStreak.class))).thenAnswer(i -> i.getArgument(0));

        DailyStreak updated = streakService.checkAndUpdateStreak(testStudent);
        assertEquals(1, updated.getCurrentStreak());
    }

    @Test
    void claimDailyBonus_PreventsDoubleClaimAndUsesLedger() {
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(rewardLedgerService.applyReward(eq(testStudent), anyString(), eq("STREAK"), anyString(), anyInt(), anyInt(), anyString()))
                .thenReturn(true);

        ClaimRewardResponseDto first = streakService.claimStreakBonus(testStudent);
        assertTrue(first.isSuccess());
        assertEquals(LocalDate.now(), testStreak.getLastBonusClaimedDate());

        ClaimRewardResponseDto second = streakService.claimStreakBonus(testStudent);
        assertFalse(second.isSuccess());
    }
}
