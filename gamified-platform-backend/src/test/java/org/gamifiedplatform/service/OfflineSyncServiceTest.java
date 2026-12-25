package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OfflineSyncServiceTest {

    @Mock private LessonRepository lessonRepo;
    @Mock private QuizRepository quizRepo;
    @Mock private NotificationService notificationService;
    @Mock private QuizAttemptScoringService scoringService;

    @InjectMocks
    private OfflineSyncService offlineSyncService;

    private Student testStudent;

    @BeforeEach
    void setUp() {
        Parent parent = Parent.builder().parentId(10L).email("parent@edu.in").build();
        testStudent = Student.builder()
                .studentId(1L).name("Deepak").xp(100).coins(50).level(2)
                .parent(parent).parentLinkVerified(true).build();
    }

    @Test
    void conflictServerWon_DoesNotNotifyParentOrAwardRewards() {
        SyncProgressItemDto item = SyncProgressItemDto.builder()
                .clientSyncId("offline-1")
                .lessonId(10L)
                .answers(List.of(new SubmittedAnswerDto(1L, "Wrong")))
                .build();

        when(scoringService.processAttempt(any(), eq("offline-1"), eq(10L), any(), any(), any(), eq("OFFLINE_SYNC"), eq(false)))
                .thenReturn(QuizSubmitResponseDto.builder()
                        .attemptId("offline-1")
                        .status("CONFLICT_SERVER_WON")
                        .xpAwarded(0)
                        .coinsAwarded(0)
                        .build());

        SyncResponseDto res = offlineSyncService.syncProgress(testStudent, new SyncProgressRequest(List.of(item)));

        assertEquals(1, res.getProcessedCount());
        assertEquals(0, res.getSuccessCount());
        assertEquals(1, res.getConflictCount());
        assertEquals("CONFLICT_SERVER_WON", res.getItemStatuses().get("offline-1"));
        verifyNoInteractions(notificationService);
    }

    @Test
    void duplicateAttempt_IgnoredWithoutSideEffects() {
        SyncProgressItemDto item = SyncProgressItemDto.builder()
                .clientSyncId("dup-1")
                .lessonId(10L)
                .answers(List.of(new SubmittedAnswerDto(1L, "A")))
                .build();

        when(scoringService.processAttempt(any(), eq("dup-1"), eq(10L), any(), any(), any(), eq("OFFLINE_SYNC"), eq(false)))
                .thenReturn(QuizSubmitResponseDto.builder()
                        .attemptId("dup-1")
                        .status("DUPLICATE_IGNORED")
                        .duplicate(true)
                        .build());

        SyncResponseDto res = offlineSyncService.syncProgress(testStudent, new SyncProgressRequest(List.of(item)));

        assertEquals("DUPLICATE_IGNORED", res.getItemStatuses().get("dup-1"));
        assertEquals(0, res.getSuccessCount());
        verifyNoInteractions(notificationService);
    }

    @Test
    void missingAnswers_RejectedExplicitly() {
        SyncProgressItemDto item = SyncProgressItemDto.builder()
                .clientSyncId("no-ans-1")
                .lessonId(10L)
                .answers(List.of())
                .build();

        SyncResponseDto res = offlineSyncService.syncProgress(testStudent, new SyncProgressRequest(List.of(item)));

        assertEquals("ERROR_ANSWERS_REQUIRED", res.getItemStatuses().get("no-ans-1"));
        verifyNoInteractions(scoringService);
    }

    @Test
    void syncRewards_DirectClientXpDisabled() {
        assertThrows(IllegalArgumentException.class,
                () -> offlineSyncService.syncRewards(testStudent, new SyncRewardsRequest()));
    }
}
