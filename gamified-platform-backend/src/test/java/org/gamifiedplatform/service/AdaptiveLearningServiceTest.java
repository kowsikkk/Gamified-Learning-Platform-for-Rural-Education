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
    @Mock private BayesianKnowledgeTracingService bktService;

    @InjectMocks
    private AdaptiveLearningService adaptiveService;

    private Student student;
    private Course mediumCourse;
    private Course easyCourse;
    private Lesson mediumLesson;
    private Lesson easyAltLesson;

    @BeforeEach
    void setUp() {
        student = Student.builder().studentId(1L).name("Kavi").studentClass("5").build();
        mediumCourse = Course.builder().courseId(1L).title("Math Medium").difficulty("MEDIUM").grade(5).build();
        easyCourse = Course.builder().courseId(2L).title("Math Basics").difficulty("EASY").grade(5).build();
        mediumLesson = Lesson.builder().lessonId(10L).title("Fractions").course(mediumCourse).build();
        easyAltLesson = Lesson.builder().lessonId(20L).title("Intro Numbers").course(easyCourse).build();
        easyCourse.setLessons(List.of(easyAltLesson));
    }

    @Test
    void coldStartPrior_StartsWithEasyFoundation() {
        StudentKnowledgeState prior = StudentKnowledgeState.builder()
                .topicKey("LESSON:10").masteryProbability(0.25).pInit(0.25).pLearn(0.15).pGuess(0.20).pSlip(0.10)
                .observationCount(0).parameterSource("CONFIGURED_PRIOR").build();
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(bktService.getOrDefaultState(student, mediumLesson)).thenReturn(prior);
        when(bktService.selectDifficulty(0.25, 0)).thenReturn("EASY");
        when(bktService.selectAction(0.25, 0)).thenReturn("START_FOUNDATION");
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of());
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse, easyCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("BKT", rec.getAlgorithm());
        assertEquals("EASY", rec.getRecommendedDifficulty());
        assertEquals("START_FOUNDATION", rec.getAction());
        assertEquals("CONFIGURED_PRIOR", rec.getParameterSource());
        assertEquals(0.25, rec.getMasteryProbability());
        assertEquals(1, rec.getAlternativePractice().size());
    }

    @Test
    void highBktMastery_AdvancesToHard() {
        StudentKnowledgeState mastered = StudentKnowledgeState.builder()
                .topicKey("LESSON:10").masteryProbability(0.91).pInit(0.25).pLearn(0.15).pGuess(0.20).pSlip(0.10)
                .observationCount(4).parameterSource("CONFIGURED_PRIOR").build();
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(bktService.getOrDefaultState(student, mediumLesson)).thenReturn(mastered);
        when(bktService.selectDifficulty(0.91, 4)).thenReturn("HARD");
        when(bktService.selectAction(0.91, 4)).thenReturn("ADVANCE_CHALLENGE");
        when(bktService.getMasteryThreshold()).thenReturn(0.80);
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of());
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("HARD", rec.getRecommendedDifficulty());
        assertEquals("ADVANCE_CHALLENGE", rec.getAction());
        assertTrue(rec.isMasteryAchieved());
        assertTrue(rec.getAlternativePractice().isEmpty());
    }

    @Test
    void lowBktMastery_RecommendsEasyGuidedPractice() {
        StudentKnowledgeState low = StudentKnowledgeState.builder()
                .topicKey("LESSON:10").masteryProbability(0.21).pInit(0.25).pLearn(0.15).pGuess(0.20).pSlip(0.10)
                .observationCount(3).parameterSource("CONFIGURED_PRIOR").build();
        when(lessonRepo.findById(10L)).thenReturn(Optional.of(mediumLesson));
        when(bktService.getOrDefaultState(student, mediumLesson)).thenReturn(low);
        when(bktService.selectDifficulty(0.21, 3)).thenReturn("EASY");
        when(bktService.selectAction(0.21, 3)).thenReturn("PRACTICE_EASIER");
        when(bktService.getDevelopingThreshold()).thenReturn(0.45);
        when(bktService.getMasteryThreshold()).thenReturn(0.80);
        when(gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(1L)).thenReturn(List.of());
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L)).thenReturn(List.of());
        when(courseRepo.findByGrade(5)).thenReturn(List.of(mediumCourse, easyCourse));

        AdaptiveRecommendationDto rec = adaptiveService.evaluateForLesson(student, 10L);

        assertEquals("EASY", rec.getRecommendedDifficulty());
        assertEquals("PRACTICE_EASIER", rec.getAction());
        assertFalse(rec.isMasteryAchieved());
        assertEquals(20L, rec.getAlternativePractice().get(0).get("lessonId"));
    }
}
