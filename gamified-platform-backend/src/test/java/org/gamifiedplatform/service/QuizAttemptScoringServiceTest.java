package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.QuizQuestionDto;
import org.gamifiedplatform.dto.QuizSubmitResponseDto;
import org.gamifiedplatform.dto.SubmittedAnswerDto;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuizAttemptScoringServiceTest {

    @Mock private LessonRepository lessonRepo;
    @Mock private QuizRepository quizRepo;
    @Mock private QuizAttemptRepository attemptRepo;
    @Mock private ProgressRepository progressRepo;
    @Mock private StudentRepository studentRepo;
    @Mock private BadgeRepository badgeRepo;
    @Mock private StudentBadgeRepository studentBadgeRepo;
    @Mock private RewardLedgerService rewardLedgerService;
    @Mock private GameHistoryService gameHistoryService;
    @Mock private MissionService missionService;
    @Mock private WeeklyChallengeService weeklyChallengeService;
    @Mock private AchievementService achievementService;
    @Mock private NotificationService notificationService;
    @Mock private BayesianKnowledgeTracingService bktService;

    @InjectMocks
    private QuizAttemptScoringService scoringService;

    private Student student;
    private Lesson lesson;
    private List<Quiz> quizzes;

    @BeforeEach
    void setUp() {
        student = Student.builder().studentId(1L).name("Mala").email("mala@edu.in").xp(0).coins(0).level(1).build();
        Course course = Course.builder().courseId(1L).title("Science").build();
        lesson = Lesson.builder().lessonId(5L).title("Plants").course(course).gameType(GameType.BALLOON_POP).build();
        quizzes = List.of(
                Quiz.builder().quizId(1L).question("Q1?").option1("Chlorophyll").option2("Water").correctAnswer("Chlorophyll").xpReward(20).lesson(lesson).build(),
                Quiz.builder().quizId(2L).question("Q2?").option1("Sun").option2("Moon").correctAnswer("Sun").xpReward(20).lesson(lesson).build()
        );
    }

    @Test
    void safeQuestionDtos_OmitCorrectAnswer() {
        List<QuizQuestionDto> dtos = scoringService.toSafeQuestionDtos(lesson, quizzes);
        assertEquals(2, dtos.size());
        assertNotNull(dtos.get(0).getContentVersion());
        // QuizQuestionDto has no correctAnswer field by design
        assertEquals("Q1?", dtos.get(0).getQuestion());
    }

    @Test
    void processAttempt_CalculatesMarksAndRewardsServerSide() {
        when(attemptRepo.findByAttemptId("att-1")).thenReturn(Optional.empty());
        when(lessonRepo.findById(5L)).thenReturn(Optional.of(lesson));
        when(quizRepo.findByLesson_LessonId(5L)).thenReturn(quizzes);
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 5L)).thenReturn(List.of());
        when(progressRepo.findByStudent_StudentId(1L)).thenReturn(List.of());
        when(achievementService.evaluateAndAwardAchievements(any(), anyInt(), anyInt(), anyInt())).thenReturn(List.of());

        List<SubmittedAnswerDto> answers = List.of(
                new SubmittedAnswerDto(1L, "chlorophyll"), // case-insensitive correct
                new SubmittedAnswerDto(2L, "Moon")         // wrong
        );

        QuizSubmitResponseDto res = scoringService.processAttempt(
                student, "att-1", 5L, null, answers, 45, "ONLINE", false);

        assertEquals("SYNCED", res.getStatus());
        assertEquals(1, res.getCorrectAnswers());
        assertEquals(2, res.getTotalQuestions());
        assertEquals(50, res.getScorePercentage());
        assertEquals(20, res.getXpCalculated());
        assertEquals(20, res.getXpAwarded());
        assertEquals(2, res.getCoinsAwarded());
        verify(rewardLedgerService, times(1)).applyReward(eq(student), eq("ATTEMPT:att-1"), eq("ONLINE"), eq("att-1"), eq(20), eq(2), anyString());
        verify(bktService, times(1)).recordAttemptObservations(eq(student), eq(lesson), eq("att-1"), eq(List.of(true, false)));
    }

    @Test
    void processAttempt_IgnoresDuplicateAttemptId() {
        QuizAttempt prior = QuizAttempt.builder().attemptId("att-dup").scorePercentage(100).correctAnswers(2).totalQuestions(2).xpCalculated(40).coinsCalculated(4).build();
        when(attemptRepo.findByAttemptId("att-dup")).thenReturn(Optional.of(prior));

        QuizSubmitResponseDto res = scoringService.processAttempt(
                student, "att-dup", 5L, null, List.of(), 10, "OFFLINE_SYNC", true);

        assertTrue(res.isDuplicate());
        assertEquals("DUPLICATE_IGNORED", res.getStatus());
        assertEquals(0, res.getXpAwarded());
        assertEquals(0, res.getCoinsAwarded());
        verifyNoInteractions(rewardLedgerService, gameHistoryService, missionService, weeklyChallengeService, achievementService, bktService);
    }

    @Test
    void processAttempt_ConflictServerWonHasNoSideEffects() {
        Progress better = Progress.builder().progressId(99L).student(student).lesson(lesson)
                .status("COMPLETED").score(100).bestScore(100).xpAwarded(40).coinsAwarded(4).build();
        when(attemptRepo.findByAttemptId("att-low")).thenReturn(Optional.empty());
        when(lessonRepo.findById(5L)).thenReturn(Optional.of(lesson));
        when(quizRepo.findByLesson_LessonId(5L)).thenReturn(quizzes);
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 5L)).thenReturn(List.of(better));

        QuizSubmitResponseDto res = scoringService.processAttempt(
                student, "att-low", 5L, null, List.of(new SubmittedAnswerDto(1L, "Wrong")), 30, "OFFLINE_SYNC", true);

        assertEquals("CONFLICT_SERVER_WON", res.getStatus());
        assertEquals(0, res.getXpAwarded());
        verifyNoInteractions(rewardLedgerService, gameHistoryService, missionService, weeklyChallengeService, achievementService, notificationService, bktService);
    }
}
