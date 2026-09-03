package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.SyncProgressItemDto;
import org.gamifiedplatform.dto.SyncProgressRequest;
import org.gamifiedplatform.dto.SyncResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OfflineSyncServiceTest {

    @Mock
    private LessonRepository lessonRepo;

    @Mock
    private QuizRepository quizRepo;

    @Mock
    private ProgressRepository progressRepo;

    @Mock
    private StudentRepository studentRepo;

    @Mock
    private BadgeRepository badgeRepo;

    @Mock
    private StudentBadgeRepository studentBadgeRepo;

    @Mock
    private MissionService missionService;

    @Mock
    private WeeklyChallengeService weeklyChallengeService;

    @Mock
    private AchievementService achievementService;

    @Mock
    private GameHistoryService gameHistoryService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private OfflineSyncService offlineSyncService;

    private Student testStudent;
    private Lesson testLesson;

    @BeforeEach
    void setUp() {
        testStudent = new Student();
        testStudent.setStudentId(1L);
        testStudent.setName("Deepak");
        testStudent.setXp(100);
        testStudent.setCoins(50);
        testStudent.setLevel(2);

        Course course = new Course();
        course.setCourseId(1L);
        course.setTitle("Mathematics");

        testLesson = new Lesson();
        testLesson.setLessonId(10L);
        testLesson.setTitle("Basic Fractions");
        testLesson.setCourse(course);
        testLesson.setGameType(GameType.BALLOON_POP);
    }

    @Test
    void testSyncProgress_ServerConflictPreservedWhenServerScoreHigher() {
        Progress existingProgress = Progress.builder()
                .progressId(100L)
                .student(testStudent)
                .lesson(testLesson)
                .status("COMPLETED")
                .score(90)
                .bestScore(90)
                .xpAwarded(45)
                .coinsAwarded(20)
                .build();

        SyncProgressItemDto item = new SyncProgressItemDto();
        item.setClientSyncId("offline-uuid-1");
        item.setLessonId(10L);
        item.setScore(70);
        item.setXpEarned(35);
        item.setCoinsEarned(15);
        item.setTotalQuestions(10);
        item.setCorrectAnswers(7);

        SyncProgressRequest req = new SyncProgressRequest();
        req.setItems(List.of(item));

        when(lessonRepo.findById(10L)).thenReturn(Optional.of(testLesson));
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L))
                .thenReturn(List.of(existingProgress));
        when(studentRepo.save(any(Student.class))).thenAnswer(i -> i.getArgument(0));

        SyncResponseDto response = offlineSyncService.syncProgress(testStudent, req);

        assertEquals(1, response.getProcessedCount());
        assertEquals(1, response.getConflictCount());
        assertEquals("CONFLICT_SERVER_WON", response.getItemStatuses().get("offline-uuid-1"));
        assertEquals(90, existingProgress.getBestScore());
    }

    @Test
    void testSyncProgress_UpdatesWhenOfflineScoreIsHigher() {
        Progress existingProgress = Progress.builder()
                .progressId(101L)
                .student(testStudent)
                .lesson(testLesson)
                .status("COMPLETED")
                .score(60)
                .bestScore(60)
                .xpAwarded(30)
                .coinsAwarded(10)
                .build();

        SyncProgressItemDto item = new SyncProgressItemDto();
        item.setClientSyncId("offline-uuid-2");
        item.setLessonId(10L);
        item.setScore(100);
        item.setXpEarned(50);
        item.setCoinsEarned(25);
        item.setTotalQuestions(10);
        item.setCorrectAnswers(10);

        SyncProgressRequest req = new SyncProgressRequest();
        req.setItems(List.of(item));

        when(lessonRepo.findById(10L)).thenReturn(Optional.of(testLesson));
        when(progressRepo.findByStudent_StudentIdAndLesson_LessonId(1L, 10L))
                .thenReturn(List.of(existingProgress));
        when(progressRepo.save(any(Progress.class))).thenAnswer(i -> i.getArgument(0));
        when(studentRepo.save(any(Student.class))).thenAnswer(i -> i.getArgument(0));

        SyncResponseDto response = offlineSyncService.syncProgress(testStudent, req);

        assertEquals(1, response.getProcessedCount());
        assertEquals(0, response.getConflictCount());
        assertEquals(1, response.getSuccessCount());
        assertEquals(100, existingProgress.getBestScore());
        assertEquals(120, testStudent.getXp()); // +20 diff added
        assertEquals(65, testStudent.getCoins()); // +15 diff added
        verify(progressRepo, times(1)).save(existingProgress);
    }
}
