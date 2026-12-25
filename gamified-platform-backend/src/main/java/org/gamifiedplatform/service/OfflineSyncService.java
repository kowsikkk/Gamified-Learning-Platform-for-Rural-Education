package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class OfflineSyncService {

    private final LessonRepository lessonRepo;
    private final QuizRepository quizRepo;
    private final NotificationService notificationService;
    private final QuizAttemptScoringService scoringService;

    @Transactional(readOnly = true)
    public OfflineLessonBundleDto downloadLessonBundle(Long lessonId) {
        Lesson lesson = lessonRepo.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("Lesson not found with id: " + lessonId));

        List<Quiz> quizzes = quizRepo.findByLesson_LessonId(lessonId);
        Course course = lesson.getCourse();
        String contentVersion = scoringService.computeContentVersion(lesson, quizzes);

        List<String> offlineExplanations = new ArrayList<>();
        if (lesson.getDescription() != null && !lesson.getDescription().isBlank()) {
            offlineExplanations.add(lesson.getDescription());
        }
        for (Quiz q : quizzes) {
            if (q.getQuestion() != null && q.getCorrectAnswer() != null) {
                offlineExplanations.add(q.getQuestion() + " → " + q.getCorrectAnswer());
            }
        }

        List<String> resources = new ArrayList<>();
        if (lesson.getVideoUrl() != null && !lesson.getVideoUrl().isBlank()) {
            resources.add(lesson.getVideoUrl());
        }

        return OfflineLessonBundleDto.builder()
                .lesson(lesson)
                .courseId(course != null ? course.getCourseId() : null)
                .courseTitle(course != null ? course.getTitle() : "General Course")
                .grade(course != null ? course.getGrade() : null)
                .subject(course != null ? course.getTitle() : "General")
                .quizzes(quizzes)
                .gameType(lesson.getGameType() != null ? lesson.getGameType().name() : "BALLOON_POP")
                .bundleVersion("2.0.0")
                .contentVersion(contentVersion)
                .offlineExplanations(offlineExplanations)
                .resources(resources)
                .downloadedAtTimestamp(System.currentTimeMillis())
                .rewardNotice("Offline results are provisional. Official scores, XP, and coins are verified by the server during sync.")
                .build();
    }

    @Transactional
    public SyncResponseDto syncProgress(Student student, SyncProgressRequest req) {
        if (req == null || req.getItems() == null || req.getItems().isEmpty()) {
            return SyncResponseDto.builder()
                    .student(student)
                    .processedCount(0)
                    .successCount(0)
                    .conflictCount(0)
                    .itemStatuses(Collections.emptyMap())
                    .unlockedAchievements(Collections.emptyList())
                    .unlockedBadges(Collections.emptyList())
                    .message("No items to sync")
                    .build();
        }

        Map<String, String> statuses = new LinkedHashMap<>();
        List<String> allUnlockedAchievements = new ArrayList<>();
        List<String> allUnlockedBadges = new ArrayList<>();
        int processed = 0;
        int success = 0;
        int conflicts = 0;
        int duplicates = 0;

        for (SyncProgressItemDto item : req.getItems()) {
            processed++;
            String syncId = (item.getClientSyncId() != null && !item.getClientSyncId().isBlank())
                    ? item.getClientSyncId().trim()
                    : ("item-" + processed);

            if (item.getLessonId() == null) {
                statuses.put(syncId, "ERROR_INVALID_LESSON");
                continue;
            }
            if (item.getAnswers() == null || item.getAnswers().isEmpty()) {
                statuses.put(syncId, "ERROR_ANSWERS_REQUIRED");
                continue;
            }

            try {
                QuizSubmitResponseDto result = scoringService.processAttempt(
                        student,
                        syncId,
                        item.getLessonId(),
                        item.getContentVersion(),
                        item.getAnswers(),
                        item.getTimeSpentSeconds(),
                        "OFFLINE_SYNC",
                        false
                );

                statuses.put(syncId, result.getStatus());
                if ("SYNCED".equals(result.getStatus())) {
                    success++;
                    if (result.getUnlockedAchievements() != null) {
                        allUnlockedAchievements.addAll(result.getUnlockedAchievements());
                    }
                    if (result.getUnlockedBadges() != null) {
                        allUnlockedBadges.addAll(result.getUnlockedBadges());
                    }
                } else if ("CONFLICT_SERVER_WON".equals(result.getStatus())) {
                    conflicts++;
                } else if ("DUPLICATE_IGNORED".equals(result.getStatus())) {
                    duplicates++;
                }
            } catch (NoSuchElementException e) {
                statuses.put(syncId, "ERROR_LESSON_NOT_FOUND");
            } catch (IllegalArgumentException e) {
                log.warn("Rejected offline sync item {}: {}", syncId, e.getMessage());
                statuses.put(syncId, "ERROR_INVALID_ITEM");
            } catch (Exception e) {
                log.error("Transient failure syncing item {}", syncId, e);
                statuses.put(syncId, "ERROR_RETRYABLE");
            }
        }

        // Notify parent ONLY when at least one new offline attempt actually synced
        if (success > 0 && student.getParent() != null
                && !Boolean.FALSE.equals(student.getParentLinkVerified())
                && student.getParent().getEmail() != null) {
            notificationService.send(
                    student.getParent().getEmail(),
                    "PARENT",
                    "📚 Offline Learning Synced",
                    student.getName() + " synchronized " + success + " verified offline learning attempt(s).",
                    "PARENT_ALERT",
                    "/parent/dashboard"
            );
        }

        return SyncResponseDto.builder()
                .student(student)
                .processedCount(processed)
                .successCount(success)
                .conflictCount(conflicts)
                .itemStatuses(statuses)
                .unlockedAchievements(allUnlockedAchievements)
                .unlockedBadges(allUnlockedBadges)
                .message("Sync complete: " + success + " synced, " + duplicates + " duplicate(s) ignored, " + conflicts + " conflict(s) kept server best.")
                .build();
    }

    public Student syncRewards(Student student, SyncRewardsRequest req) {
        throw new IllegalArgumentException(
                "Direct client reward sync is disabled. Official XP and coins are calculated server-side from verified quiz attempts.");
    }
}
