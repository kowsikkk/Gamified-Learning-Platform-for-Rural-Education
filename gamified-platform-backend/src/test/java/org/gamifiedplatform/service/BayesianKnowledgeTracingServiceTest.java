package org.gamifiedplatform.service;

import org.gamifiedplatform.entity.Course;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentKnowledgeState;
import org.gamifiedplatform.repository.StudentKnowledgeStateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BayesianKnowledgeTracingServiceTest {

    @Mock private StudentKnowledgeStateRepository stateRepo;
    @InjectMocks private BayesianKnowledgeTracingService bktService;

    private Student student;
    private Lesson lesson;

    @BeforeEach
    void setUp() {
        student = Student.builder().studentId(1L).name("Kavi").build();
        Course course = Course.builder().courseId(1L).title("Science").build();
        lesson = Lesson.builder().lessonId(10L).title("Photosynthesis").course(course).build();
    }

    @Test
    void updateMastery_MatchesExactCorbettAndersonEquations() {
        // Priors: P(L0)=0.25, P(T)=0.15, P(G)=0.20, P(S)=0.10
        double expectedPosteriorCorrect = (0.25 * 0.90) / ((0.25 * 0.90) + (0.75 * 0.20)); // 0.225 / 0.375 = 0.60
        double expectedAfterCorrect = expectedPosteriorCorrect + (1.0 - expectedPosteriorCorrect) * 0.15; // 0.66
        assertEquals(expectedAfterCorrect, bktService.updateMastery(0.25, true, 0.15, 0.20, 0.10), 1e-6);

        double expectedPosteriorWrong = (0.25 * 0.10) / ((0.25 * 0.10) + (0.75 * 0.80)); // 0.025 / 0.625 = 0.04
        double expectedAfterWrong = expectedPosteriorWrong + (1.0 - expectedPosteriorWrong) * 0.15; // 0.184
        assertEquals(expectedAfterWrong, bktService.updateMastery(0.25, false, 0.15, 0.20, 0.10), 1e-6);
    }

    @Test
    void recordAttemptObservations_SequentialCorrectRaisesMasteryAndPreventsDuplicateUpdate() {
        when(stateRepo.findByStudent_StudentIdAndTopicKey(1L, "LESSON:10")).thenReturn(Optional.empty());
        when(stateRepo.save(any(StudentKnowledgeState.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentKnowledgeState updated = bktService.recordAttemptObservations(
                student, lesson, "att-100", List.of(true, true, true));

        assertNotNull(updated);
        assertEquals(3, updated.getObservationCount());
        assertEquals(3, updated.getCorrectCount());
        assertEquals("CONFIGURED_PRIOR", updated.getParameterSource());
        assertTrue(updated.getMasteryProbability() > 0.80, "3 consecutive correct answers should exceed 0.80 mastery");
        assertEquals("att-100", updated.getLastAttemptId());

        // Replay same attemptId -> idempotent, must NOT double-update or save again
        when(stateRepo.findByStudent_StudentIdAndTopicKey(1L, "LESSON:10")).thenReturn(Optional.of(updated));
        StudentKnowledgeState replayed = bktService.recordAttemptObservations(
                student, lesson, "att-100", List.of(true, true, true));
        assertEquals(3, replayed.getObservationCount());
        verify(stateRepo, times(1)).save(any(StudentKnowledgeState.class));
    }

    @Test
    void selectDifficulty_MapsMasteryProbabilitiesAccurately() {
        assertEquals("EASY", bktService.selectDifficulty(0.95, 0)); // cold-start always Easy
        assertEquals("EASY", bktService.selectDifficulty(0.30, 2));
        assertEquals("MEDIUM", bktService.selectDifficulty(0.60, 2));
        assertEquals("HARD", bktService.selectDifficulty(0.85, 3));
    }
}
