package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.AdaptiveRecommendationDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdaptiveLearningServiceTest {

    @Mock private LessonRepository lessonRepo;
    @Mock private CourseRepository courseRepo;
    @Mock private ProgressRepository progressRepo;
    @Mock private GameHistoryRepository gameHistoryRepo;

    @InjectMocks
    private AdaptiveLearningService adaptiveService;

    private Student student;
    private Course mediumCourse;
    private Course easyCourse;
    private Lesson mediumLesson;
    private Lesson easyAltLesson;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(adaptiveService, "masteryThreshold", 85.0);
        ReflectionTestUtils.setField(adaptiveService, "strugglingThreshold", 60.0);
        ReflectionTestUtils.setField(adaptiveService, "varianceThreshold", 25.0);

        student = Student.builder().studentId(1L).name("Kavi").studentClass("5").build();
        mediumCourse = Course.builder().courseId(1L).title("Math Medium").difficulty("MEDIUM").grade(5).build();
        easyCourse = Course.builder().courseId(2L).title("Math Basics").difficulty("EASY").grade(5).build();
        mediumLesson = Lesson.builder().lessonId(10L).title("Fractions").course(mediumCourse).build();
        easyAltLesson = Lesson.builder().lessonId(20L).title("Intro Numbers").course(easyCourse).build();
        easyCourse.setLessons(List.of(easyAltLesson));
    }

    @Test
    void strugglingStudent_StepsDownToEasyWithExplanationAndRealAlternative() {
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of(
                GameHistory.builder().lesson(mediumLesson).score(40).playedAt(LocalDateTime.now()).build(),
                GameHistory.builder().lesson(mediumLesson).score(50).playedAt(LocalDateTime.now().minusDays(1)).build()
        ));
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse, easyCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("EASY", rec.getRecommendedDifficulty());
        assertEquals("PRACTICE_EASIER", rec.getAction());
        assertFalse(rec.isMasteryAchieved());
        assertTrue(rec.getExplanation().contains("45.0%"));
        assertEquals(1, rec.getAlternativePractice().size());
        assertEquals(20L, rec.getAlternativePractice().get(0).get("lessonId"));
    }

    @Test
    void masteredStudent_AdvancesToHard() {
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of(
                GameHistory.builder().lesson(mediumLesson).score(92).playedAt(LocalDateTime.now()).build(),
                GameHistory.builder().lesson(mediumLesson).score(88).playedAt(LocalDateTime.now().minusDays(1)).build()
        ));
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("HARD", rec.getRecommendedDifficulty());
        assertEquals("ADVANCE_CHALLENGE", rec.getAction());
        assertTrue(rec.isMasteryAchieved());
        assertTrue(rec.getAlternativePractice().isEmpty()); // Never fabricates fake lessons
    }

    @Test
    void inconsistentStudent_RevisesCurrentDifficulty() {
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of(
                GameHistory.builder().lesson(mediumLesson).score(95).playedAt(LocalDateTime.now()).build(),
                GameHistory.builder().lesson(mediumLesson).score(45).playedAt(LocalDateTime.now().minusDays(1)).build()
        ));
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("MEDIUM", rec.getRecommendedDifficulty());
        assertEquals("MAINTAIN_AND_REVISE", rec.getAction());
        assertEquals(50.0, rec.getScoreVariance());
    }
}
