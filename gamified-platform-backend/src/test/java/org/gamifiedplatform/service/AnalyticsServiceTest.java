package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.AdminAnalyticsDto;
import org.gamifiedplatform.dto.TeacherAnalyticsDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private StudentRepository studentRepo;
    @Mock private TeacherRepository teacherRepo;
    @Mock private ParentRepository parentRepo;
    @Mock private CourseRepository courseRepo;
    @Mock private LessonRepository lessonRepo;
    @Mock private ProgressRepository progressRepo;
    @Mock private GameHistoryRepository gameHistoryRepo;
    @Mock private QuizAttemptRepository quizAttemptRepo;
    @Mock private StudentAchievementRepository achievementRepo;
    @Mock private DailyStreakRepository dailyStreakRepo;
    @Mock private StudentAccessService studentAccessService;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void teacherWithNoCourses_ReceivesEmptyReportNotGlobalData() {
        Teacher t = Teacher.builder().teacherId(1L).email("newteacher@edu.in").build();
        when(teacherRepo.findByEmail("newteacher@edu.in")).thenReturn(Optional.of(t));
        when(courseRepo.findByTeacher_TeacherId(1L)).thenReturn(List.of());

        TeacherAnalyticsDto dto = analyticsService.getTeacherAnalytics("newteacher@edu.in");

        assertEquals(0.0, dto.getClassAverageScore());
        assertEquals(0, dto.getTotalStudentsEnrolled());
        assertEquals(0, dto.getTotalLessonsPublished());
        assertEquals(0, dto.getAverageCompletionTimeSeconds());
        assertTrue(dto.getTopStudents().isEmpty());
        verifyNoInteractions(progressRepo, gameHistoryRepo, studentRepo);
    }

    @Test
    void adminAnalytics_UsesRealDatabaseRecordsNoFakeDistributions() {
        when(studentRepo.count()).thenReturn(2L);
        when(teacherRepo.count()).thenReturn(1L);
        when(parentRepo.count()).thenReturn(2L);
        when(courseRepo.count()).thenReturn(1L);
        when(lessonRepo.count()).thenReturn(3L);
        when(gameHistoryRepo.count()).thenReturn(4L);
        when(progressRepo.countByStatus("COMPLETED")).thenReturn(3L);
        when(studentRepo.findAll()).thenReturn(List.of(
                Student.builder().studentId(1L).xp(100).studentClass("5").village("V1").school("S1").createdAt(LocalDateTime.of(2026, 1, 10, 10, 0)).build(),
                Student.builder().studentId(2L).xp(200).studentClass("6").village("V2").school("S1").createdAt(LocalDateTime.of(2026, 2, 10, 10, 0)).build()
        ));
        when(progressRepo.findByStatus("COMPLETED")).thenReturn(List.of(
                Progress.builder().bestScore(80).build(),
                Progress.builder().bestScore(100).build()
        ));

        AdminAnalyticsDto dto = analyticsService.getAdminAnalytics();

        assertEquals(4L, dto.getTotalGamesPlayed());
        assertEquals(3L, dto.getTotalLessonsCompleted());
        assertEquals(150L, dto.getAveragePlatformXp());
        assertEquals(90.0, dto.getAveragePlatformScore());
        assertEquals(2, dto.getGradeDistribution().size()); // Real Class 5 and Class 6 only
        assertEquals(2, dto.getMonthlyGrowth().size());     // Real 2026-01 and 2026-02 only
    }
}
