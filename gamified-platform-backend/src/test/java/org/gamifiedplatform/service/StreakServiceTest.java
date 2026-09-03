package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.ClaimRewardResponseDto;
import org.gamifiedplatform.entity.DailyStreak;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.DailyStreakRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StreakServiceTest {

    @Mock
    private DailyStreakRepository streakRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private StreakService streakService;

    private Student testStudent;
    private DailyStreak testStreak;

    @BeforeEach
    void setUp() {
        testStudent = new Student();
        testStudent.setStudentId(1L);
        testStudent.setName("Ravi Kumar");
        testStudent.setEmail("ravi@gmail.com");
        testStudent.setXp(100);
        testStudent.setCoins(50);
        testStudent.setLevel(2);

        testStreak = new DailyStreak();
        testStreak.setId(1L);
        testStreak.setStudent(testStudent);
        testStreak.setCurrentStreak(1);
        testStreak.setLongestStreak(1);
        testStreak.setLastActivityDate(LocalDate.now().minusDays(1));
    }

    @Test
    void testCheckAndUpdateStreak_IncrementsOnConsecutiveDay() {
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(streakRepository.save(any(DailyStreak.class))).thenAnswer(i -> i.getArgument(0));

        DailyStreak updated = streakService.checkAndUpdateStreak(testStudent);

        assertEquals(2, updated.getCurrentStreak());
        assertEquals(2, updated.getLongestStreak());
        assertEquals(LocalDate.now(), updated.getLastActivityDate());
        verify(streakRepository, times(1)).save(any(DailyStreak.class));
    }

    @Test
    void testCheckAndUpdateStreak_ResetsAfterInactivity() {
        testStreak.setLastActivityDate(LocalDate.now().minusDays(3));
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(streakRepository.save(any(DailyStreak.class))).thenAnswer(i -> i.getArgument(0));

        DailyStreak updated = streakService.checkAndUpdateStreak(testStudent);

        assertEquals(1, updated.getCurrentStreak());
        assertEquals(LocalDate.now(), updated.getLastActivityDate());
    }

    @Test
    void testClaimDailyBonus_SuccessfulClaim() {
        testStreak.setLastBonusClaimedDate(LocalDate.now().minusDays(1));
        when(streakRepository.findByStudent_StudentId(1L)).thenReturn(Optional.of(testStreak));
        when(studentRepository.save(any(Student.class))).thenAnswer(i -> i.getArgument(0));

        ClaimRewardResponseDto response = streakService.claimStreakBonus(testStudent);

        assertTrue(response.isSuccess());
        assertTrue(response.getXpAdded() > 0);
        assertEquals(LocalDate.now(), testStreak.getLastBonusClaimedDate());
        verify(studentRepository, times(1)).save(testStudent);
    }
}
