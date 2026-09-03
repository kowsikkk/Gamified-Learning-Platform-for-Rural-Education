package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OfflineSyncService {

    private final LessonRepository lessonRepo;
    private final QuizRepository quizRepo;
    private final ProgressRepository progressRepo;
    private final StudentRepository studentRepo;
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final MissionService missionService;
    private final WeeklyChallengeService weeklyChallengeService;
    private final AchievementService achievementService;
    private final GameHistoryService gameHistoryService;
    private final NotificationService notificationService;

    public OfflineLessonBundleDto downloadLessonBundle(Long lessonId) {
        Lesson lesson = lessonRepo.findById(lessonId)
                .orElseThrow(() -> new RuntimeException("Lesson not found with id: " + lessonId));

        List<Quiz> quizzes = quizRepo.findByLesson_LessonId(lessonId);
        Course course = lesson.getCourse();

        return OfflineLessonBundleDto.builder()
                .lesson(lesson)
                .courseId(course != null ? course.getCourseId() : null)
                .courseTitle(course != null ? course.getTitle() : "General Course")
                .grade(course != null ? course.getGrade() : null)
                .subject(course != null ? course.getTitle() : "General")
                .quizzes(quizzes)
                .gameType(lesson.getGameType() != null ? lesson.getGameType().name() : "BALLOON_POP")
                .bundleVersion("1.0.0")
                .downloadedAtTimestamp(System.currentTimeMillis())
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
                    .message("No items to sync")
                    .build();
        }

        Map<String, String> statuses = new HashMap<>();
        List<String> allUnlockedAchievements = new ArrayList<>();
        List<String> allUnlockedBadges = new ArrayList<>();
        int processed = 0;
        int success = 0;
        int conflicts = 0;

        for (SyncProgressItemDto item : req.getItems()) {
            processed++;
            String syncId = item.getClientSyncId() != null ? item.getClientSyncId() : ("item-" + processed);

            if (item.getLessonId() == null) {
                statuses.put(syncId, "ERROR_INVALID_LESSON");
                continue;
            }

            Optional<Lesson> lessonOpt = lessonRepo.findById(item.getLessonId());
            if (lessonOpt.isEmpty()) {
                statuses.put(syncId, "ERROR_LESSON_NOT_FOUND");
                continue;
            }

            Lesson lesson = lessonOpt.get();
            int score = item.getScore() != null ? item.getScore() : 0;
            int totalQ = item.getTotalQuestions() != null ? item.getTotalQuestions() : 0;
            int correctQ = item.getCorrectAnswers() != null ? item.getCorrectAnswers() : (totalQ > 0 ? (score * totalQ / 100) : 0);
            int xpEarned = item.getXpEarned() != null ? item.getXpEarned() : (correctQ * 10);
            int coinsEarned = item.getCoinsEarned() != null ? item.getCoinsEarned() : (correctQ * 2);

            // Fetch existing progress
            List<Progress> existingList = progressRepo.findByStudent_StudentIdAndLesson_LessonId(student.getStudentId(), lesson.getLessonId());
            Progress existing = null;
            if (!existingList.isEmpty()) {
                existing = existingList.stream()
                        .max(Comparator.comparingInt(p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0)))
                        .orElse(existingList.get(0));

                for (Progress dup : existingList) {
                    if (!dup.getProgressId().equals(existing.getProgressId())) {
                        progressRepo.delete(dup);
                    }
                }
            }

            int prevXp = existing != null && existing.getXpAwarded() != null ? existing.getXpAwarded() : 0;
            int prevCoins = existing != null && existing.getCoinsAwarded() != null ? existing.getCoinsAwarded() : 0;
            int prevBest = existing != null && existing.getBestScore() != null ? existing.getBestScore()
                    : existing != null && existing.getScore() != null ? existing.getScore() : 0;

            // Conflict Resolution Rule: Server wins if server score is strictly higher; otherwise update with new best
            boolean isConflictServerWon = (existing != null && prevBest > score);

            if (isConflictServerWon) {
                conflicts++;
                statuses.put(syncId, "CONFLICT_SERVER_WON");
            } else {
                success++;
                statuses.put(syncId, "SYNCED");

                int xpDiff = Math.max(0, xpEarned - prevXp);
                int coinsDiff = Math.max(0, coinsEarned - prevCoins);

                student.setXp(student.getXp() + xpDiff);
                student.setCoins(student.getCoins() + coinsDiff);
                student.setLevel(Math.max(1, student.getXp() / 100 + 1));

                int newBest = Math.max(prevBest, score);
                int totalXpNow = Math.max(prevXp, xpEarned);
                int totalCoinsNow = Math.max(prevCoins, coinsEarned);

                if (existing != null) {
                    existing.setScore(score);
                    existing.setBestScore(newBest);
                    existing.setXpAwarded(totalXpNow);
                    existing.setCoinsAwarded(totalCoinsNow);
                    existing.setStatus("COMPLETED");
                    existing.setCompletedAt(LocalDateTime.now());
                    progressRepo.save(existing);
                } else {
                    progressRepo.save(Progress.builder()
                            .student(student)
                            .lesson(lesson)
                            .status("COMPLETED")
                            .score(score)
                            .bestScore(score)
                            .xpAwarded(xpEarned)
                            .coinsAwarded(coinsEarned)
                            .completedAt(LocalDateTime.now())
                            .build());
                }
            }

            // Log game history
            gameHistoryService.logGamePlay(
                    student,
                    lesson,
                    lesson.getGameType() != null ? lesson.getGameType() : GameType.BALLOON_POP,
                    score,
                    correctQ,
                    totalQ,
                    xpEarned,
                    coinsEarned,
                    item.getTimeSpentSeconds() != null ? item.getTimeSpentSeconds() : 60
            );

            // Track Daily Missions & Weekly Challenges
            missionService.trackEvent(student, "COMPLETE_LESSON", 1);
            missionService.trackEvent(student, "WIN_GAMES", 1);
            missionService.trackEvent(student, "EARN_XP", xpEarned);
            weeklyChallengeService.trackEvent(student, "COMPLETE_LESSONS", 1);
            weeklyChallengeService.trackEvent(student, "WIN_GAMES", 1);

            // Evaluate Achievements
            List<String> unlockedAch = achievementService.evaluateAndAwardAchievements(student, score, totalQ, correctQ);
            allUnlockedAchievements.addAll(unlockedAch);

            // Check Badges
            checkAndAwardBadges(student, score, allUnlockedBadges);
        }

        Student savedStudent = studentRepo.save(student);

        // Notify parent if student has linked parent
        if (savedStudent.getParent() != null && savedStudent.getParent().getEmail() != null) {
            notificationService.send(
                    savedStudent.getParent().getEmail(),
                    "PARENT",
                    "📚 Offline Learning Synced",
                    savedStudent.getName() + " just synced " + success + " completed offline lessons with high scores!",
                    "PARENT_ALERT",
                    "/parent/dashboard"
            );
        }

        return SyncResponseDto.builder()
                .student(savedStudent)
                .processedCount(processed)
                .successCount(success)
                .conflictCount(conflicts)
                .itemStatuses(statuses)
                .unlockedAchievements(allUnlockedAchievements)
                .unlockedBadges(allUnlockedBadges)
                .message("Sync completed successfully: " + success + " synced, " + conflicts + " conflicts handled.")
                .build();
    }

    @Transactional
    public Student syncRewards(Student student, SyncRewardsRequest req) {
        if (req != null) {
            int xp = req.getOfflineXp() != null ? req.getOfflineXp() : 0;
            int coins = req.getOfflineCoins() != null ? req.getOfflineCoins() : 0;
            if (xp > 0) student.setXp(student.getXp() + xp);
            if (coins > 0) student.setCoins(student.getCoins() + coins);
            student.setLevel(Math.max(1, student.getXp() / 100 + 1));
        }
        return studentRepo.save(student);
    }

    private void checkAndAwardBadges(Student student, int score, List<String> unlockedBadges) {
        long completedCount = progressRepo.findByStudent_StudentId(student.getStudentId())
                .stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();

        if (completedCount >= 1 && awardBadgeIfEligible(student, "Beginner")) {
            unlockedBadges.add("Beginner");
        }
        if (score == 100 && awardBadgeIfEligible(student, "Perfect Score")) {
            unlockedBadges.add("Perfect Score");
        }
        if (completedCount >= 10 && awardBadgeIfEligible(student, "Learning Champion")) {
            unlockedBadges.add("Learning Champion");
        }
        if (student.getXp() >= 500 && awardBadgeIfEligible(student, "Quiz Master")) {
            unlockedBadges.add("Quiz Master");
        }
    }

    private boolean awardBadgeIfEligible(Student student, String badgeName) {
        if (studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), badgeName)) {
            return false;
        }
        return badgeRepo.findByBadgeName(badgeName).map(badge -> {
            studentBadgeRepo.save(StudentBadge.builder()
                    .student(student)
                    .badge(badge)
                    .earnedDate(LocalDate.now())
                    .build());
            return true;
        }).orElse(false);
    }
}
