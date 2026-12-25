package org.gamifiedplatform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.dto.QuizQuestionDto;
import org.gamifiedplatform.dto.QuizSubmitResponseDto;
import org.gamifiedplatform.dto.SubmittedAnswerDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.util.TokenUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Single server-authoritative scoring & idempotency engine shared by online quiz submissions
 * and offline synchronization batches. Never trusts client-supplied score, XP, coins, or levels.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class QuizAttemptScoringService {

    private static final int COINS_PER_CORRECT = 2;
    private static final int MIN_QUESTION_XP = 1;
    private static final int MAX_QUESTION_XP = 50;

    private final LessonRepository lessonRepo;
    private final QuizRepository quizRepo;
    private final QuizAttemptRepository attemptRepo;
    private final ProgressRepository progressRepo;
    private final StudentRepository studentRepo;
    private final BadgeRepository badgeRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final RewardLedgerService rewardLedgerService;
    private final GameHistoryService gameHistoryService;
    private final MissionService missionService;
    private final WeeklyChallengeService weeklyChallengeService;
    private final AchievementService achievementService;
    private final NotificationService notificationService;
    private final BayesianKnowledgeTracingService bktService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String computeContentVersion(Lesson lesson, List<Quiz> quizzes) {
        StringBuilder sb = new StringBuilder();
        sb.append(lesson.getLessonId()).append('|').append(lesson.getTitle() != null ? lesson.getTitle() : "");
        List<Quiz> sorted = new ArrayList<>(quizzes);
        sorted.sort(Comparator.comparing(q -> q.getQuizId() != null ? q.getQuizId() : 0L));
        for (Quiz q : sorted) {
            sb.append('|')
              .append(q.getQuizId()).append(':')
              .append(q.getQuestion() != null ? q.getQuestion() : "").append(':')
              .append(q.getCorrectAnswer() != null ? q.getCorrectAnswer() : "").append(':')
              .append(q.getXpReward() != null ? q.getXpReward() : 10);
        }
        return TokenUtil.sha256(sb.toString()).substring(0, 16);
    }

    public List<QuizQuestionDto> toSafeQuestionDtos(Lesson lesson, List<Quiz> quizzes) {
        String version = computeContentVersion(lesson, quizzes);
        return quizzes.stream()
                .map(q -> QuizQuestionDto.builder()
                        .quizId(q.getQuizId())
                        .question(q.getQuestion())
                        .option1(q.getOption1())
                        .option2(q.getOption2())
                        .option3(q.getOption3())
                        .option4(q.getOption4())
                        .xpReward(clampXp(q.getXpReward()))
                        .contentVersion(version)
                        .build())
                .toList();
    }

    @Transactional
    public QuizSubmitResponseDto processAttempt(Student student,
                                                String rawAttemptId,
                                                Long lessonId,
                                                String contentVersion,
                                                List<SubmittedAnswerDto> answers,
                                                Integer timeSpentSeconds,
                                                String source,
                                                boolean sendParentNotification) {
        if (lessonId == null) {
            throw new IllegalArgumentException("Lesson ID is required.");
        }

        String attemptId = (rawAttemptId != null && !rawAttemptId.isBlank())
                ? rawAttemptId.trim()
                : UUID.randomUUID().toString();

        // 1. Idempotency check: reject duplicate attempt IDs without altering rewards/history/missions
        Optional<QuizAttempt> existingAttempt = attemptRepo.findByAttemptId(attemptId);
        if (existingAttempt.isPresent()) {
            QuizAttempt dup = existingAttempt.get();
            return QuizSubmitResponseDto.builder()
                    .attemptId(attemptId)
                    .status("DUPLICATE_IGNORED")
                    .duplicate(true)
                    .scorePercentage(dup.getScorePercentage() != null ? dup.getScorePercentage() : 0)
                    .correctAnswers(dup.getCorrectAnswers() != null ? dup.getCorrectAnswers() : 0)
                    .totalQuestions(dup.getTotalQuestions() != null ? dup.getTotalQuestions() : 0)
                    .xpCalculated(dup.getXpCalculated() != null ? dup.getXpCalculated() : 0)
                    .xpAwarded(0)
                    .coinsCalculated(dup.getCoinsCalculated() != null ? dup.getCoinsCalculated() : 0)
                    .coinsAwarded(0)
                    .totalXp(student.getXp() != null ? student.getXp() : 0)
                    .totalCoins(student.getCoins() != null ? student.getCoins() : 0)
                    .level(student.getLevel() != null ? student.getLevel() : 1)
                    .unlockedBadges(List.of())
                    .unlockedAchievements(List.of())
                    .message("Duplicate attempt ignored. No additional rewards were applied.")
                    .student(student)
                    .build();
        }

        Lesson lesson = lessonRepo.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("Lesson not found: " + lessonId));

        List<Quiz> storedQuizzes = quizRepo.findByLesson_LessonId(lessonId);
        if (storedQuizzes.isEmpty()) {
            throw new IllegalArgumentException("No stored questions found for lesson: " + lessonId);
        }

        // 2. Server-side answer validation and marks calculation
        Map<Long, Quiz> quizById = new HashMap<>();
        for (Quiz q : storedQuizzes) {
            if (q.getQuizId() != null) quizById.put(q.getQuizId(), q);
        }

        Set<Long> answeredQuestionIds = new HashSet<>();
        List<Boolean> questionOutcomes = new ArrayList<>();
        int correctCount = 0;
        int xpCalculated = 0;
        if (answers != null) {
            for (SubmittedAnswerDto ans : answers) {
                if (ans == null || ans.getQuestionId() == null || answeredQuestionIds.contains(ans.getQuestionId())) {
                    continue;
                }
                Quiz stored = quizById.get(ans.getQuestionId());
                if (stored == null) continue;
                answeredQuestionIds.add(ans.getQuestionId());

                boolean correct = isAnswerCorrect(stored.getCorrectAnswer(), ans.getSelectedAnswer());
                questionOutcomes.add(correct);
                if (correct) {
                    correctCount++;
                    xpCalculated += clampXp(stored.getXpReward());
                }
            }
        }

        int totalQuestions = storedQuizzes.size();
        int scorePercentage = Math.round((correctCount * 100.0f) / totalQuestions);
        int coinsCalculated = correctCount * COINS_PER_CORRECT;
        int safeTime = clampDuration(timeSpentSeconds);
        String resolvedVersion = (contentVersion != null && !contentVersion.isBlank())
                ? contentVersion.trim()
                : computeContentVersion(lesson, storedQuizzes);
        String serializedAnswers = serializeAnswers(answers);

        // 3. Deduplicate existing Progress rows for this student + lesson
        List<Progress> existingRows = progressRepo.findByStudent_StudentIdAndLesson_LessonId(
                student.getStudentId(), lessonId);
        Progress existing = null;
        if (!existingRows.isEmpty()) {
            existing = existingRows.stream()
                    .max(Comparator.comparingInt(p -> p.getBestScore() != null ? p.getBestScore()
                            : (p.getScore() != null ? p.getScore() : 0)))
                    .orElse(existingRows.get(0));
            for (Progress dup : existingRows) {
                if (!dup.getProgressId().equals(existing.getProgressId())) {
                    progressRepo.delete(dup);
                }
            }
        }

        int prevXp = existing != null && existing.getXpAwarded() != null ? existing.getXpAwarded() : 0;
        int prevCoins = existing != null && existing.getCoinsAwarded() != null ? existing.getCoinsAwarded() : 0;
        int prevBest = existing != null && existing.getBestScore() != null ? existing.getBestScore()
                : (existing != null && existing.getScore() != null ? existing.getScore() : 0);

        boolean isConflictServerWon = (existing != null && "OFFLINE_SYNC".equals(source) && prevBest > scorePercentage);

        if (isConflictServerWon) {
            attemptRepo.save(QuizAttempt.builder()
                    .attemptId(attemptId)
                    .student(student)
                    .lesson(lesson)
                    .contentVersion(resolvedVersion)
                    .source(source)
                    .status("CONFLICT_SERVER_WON")
                    .scorePercentage(scorePercentage)
                    .correctAnswers(correctCount)
                    .totalQuestions(totalQuestions)
                    .xpCalculated(xpCalculated)
                    .xpAwarded(0)
                    .coinsCalculated(coinsCalculated)
                    .coinsAwarded(0)
                    .timeSpentSeconds(safeTime)
                    .submittedAnswersJson(serializedAnswers)
                    .completedAt(LocalDateTime.now())
                    .build());

            // Do NOT log rewards, mission increments, or achievement farming on rejected/conflicting offline attempts
            return QuizSubmitResponseDto.builder()
                    .attemptId(attemptId)
                    .status("CONFLICT_SERVER_WON")
                    .duplicate(false)
                    .scorePercentage(scorePercentage)
                    .correctAnswers(correctCount)
                    .totalQuestions(totalQuestions)
                    .xpCalculated(xpCalculated)
                    .xpAwarded(0)
                    .coinsCalculated(coinsCalculated)
                    .coinsAwarded(0)
                    .totalXp(student.getXp() != null ? student.getXp() : 0)
                    .totalCoins(student.getCoins() != null ? student.getCoins() : 0)
                    .level(student.getLevel() != null ? student.getLevel() : 1)
                    .unlockedBadges(List.of())
                    .unlockedAchievements(List.of())
                    .message("Server already has a higher best score (" + prevBest + "%). Existing record preserved.")
                    .student(student)
                    .build();
        }

        // 4. Delta reward policy: prevent unlimited XP farming on repeated practice attempts
        int xpDelta = Math.max(0, xpCalculated - prevXp);
        int coinsDelta = Math.max(0, coinsCalculated - prevCoins);

        if (xpDelta > 0 || coinsDelta > 0) {
            rewardLedgerService.applyReward(
                    student,
                    "ATTEMPT:" + attemptId,
                    source,
                    attemptId,
                    xpDelta,
                    coinsDelta,
                    "Verified lesson attempt: " + lesson.getTitle() + " (" + scorePercentage + "%)"
            );
        } else {
            studentRepo.save(student);
        }

        int newBest = Math.max(prevBest, scorePercentage);
        int totalXpAwarded = Math.max(prevXp, xpCalculated);
        int totalCoinsAwarded = Math.max(prevCoins, coinsCalculated);
        boolean isFirstCompletion = (existing == null || !"COMPLETED".equals(existing.getStatus()));

        if (existing != null) {
            existing.setScore(scorePercentage);
            existing.setBestScore(newBest);
            existing.setXpAwarded(totalXpAwarded);
            existing.setCoinsAwarded(totalCoinsAwarded);
            existing.setStatus("COMPLETED");
            existing.setCompletedAt(LocalDateTime.now());
            progressRepo.save(existing);
        } else {
            progressRepo.save(Progress.builder()
                    .student(student)
                    .lesson(lesson)
                    .status("COMPLETED")
                    .score(scorePercentage)
                    .bestScore(scorePercentage)
                    .xpAwarded(totalXpAwarded)
                    .coinsAwarded(totalCoinsAwarded)
                    .completedAt(LocalDateTime.now())
                    .build());
        }

        // 5. Persist authoritative QuizAttempt record
        attemptRepo.save(QuizAttempt.builder()
                .attemptId(attemptId)
                .student(student)
                .lesson(lesson)
                .contentVersion(resolvedVersion)
                .source(source)
                .status("SYNCED")
                .scorePercentage(scorePercentage)
                .correctAnswers(correctCount)
                .totalQuestions(totalQuestions)
                .xpCalculated(xpCalculated)
                .xpAwarded(xpDelta)
                .coinsCalculated(coinsCalculated)
                .coinsAwarded(coinsDelta)
                .timeSpentSeconds(safeTime)
                .submittedAnswersJson(serializedAnswers)
                .completedAt(LocalDateTime.now())
                .build());

        // 6. Log GameHistory with server-calculated values & real clamped duration
        gameHistoryService.logGamePlay(
                student,
                lesson,
                lesson.getGameType() != null ? lesson.getGameType() : GameType.BALLOON_POP,
                scorePercentage,
                correctCount,
                totalQuestions,
                xpDelta,
                coinsDelta,
                safeTime
        );

        // 6b. Update probabilistic Bayesian Knowledge Tracing (BKT) state idempotently
        // (Only executed for SYNCED verified attempts; DUPLICATE_IGNORED and CONFLICT_SERVER_WON return earlier.)
        if (!questionOutcomes.isEmpty()) {
            bktService.recordAttemptObservations(student, lesson, attemptId, questionOutcomes);
        }

        // 7. Track missions & weekly challenges (non-farming: lesson completion counted once per lesson; HIGH_SCORE tracked!)
        if (isFirstCompletion) {
            missionService.trackEvent(student, "COMPLETE_LESSON", 1, lesson);
            weeklyChallengeService.trackEvent(student, "COMPLETE_LESSONS", 1);
        }
        if (xpDelta > 0) {
            missionService.trackEvent(student, "EARN_XP", xpDelta, lesson);
        }
        if (scorePercentage >= 50) {
            missionService.trackEvent(student, "WIN_GAMES", 1, lesson);
            weeklyChallengeService.trackEvent(student, "WIN_GAMES", 1);
        }
        if (scorePercentage >= 80 && (existing == null || prevBest < 80)) {
            weeklyChallengeService.trackEvent(student, "HIGH_SCORE", 1);
        }

        // 8. Evaluate achievements & badges
        List<String> unlockedAchievements = achievementService.evaluateAndAwardAchievements(
                student, scorePercentage, totalQuestions, correctCount);
        List<String> unlockedBadges = checkAndAwardBadges(student, scorePercentage);

        // 9. Notify parent on verified completion (only when online or accepted)
        if (sendParentNotification && student.getParent() != null
                && !Boolean.FALSE.equals(student.getParentLinkVerified())
                && student.getParent().getEmail() != null) {
            notificationService.send(
                    student.getParent().getEmail(),
                    "PARENT",
                    "🌟 Lesson Completed by " + student.getName(),
                    student.getName() + " completed '" + lesson.getTitle() + "' with score " + scorePercentage + "% (+" + xpDelta + " XP).",
                    "PARENT_ALERT",
                    "/parent/dashboard"
            );
        }

        return QuizSubmitResponseDto.builder()
                .attemptId(attemptId)
                .status("SYNCED")
                .duplicate(false)
                .scorePercentage(scorePercentage)
                .correctAnswers(correctCount)
                .totalQuestions(totalQuestions)
                .xpCalculated(xpCalculated)
                .xpAwarded(xpDelta)
                .coinsCalculated(coinsCalculated)
                .coinsAwarded(coinsDelta)
                .totalXp(student.getXp() != null ? student.getXp() : 0)
                .totalCoins(student.getCoins() != null ? student.getCoins() : 0)
                .level(student.getLevel() != null ? student.getLevel() : 1)
                .unlockedBadges(unlockedBadges)
                .unlockedAchievements(unlockedAchievements)
                .message(xpDelta > 0
                        ? "Score verified! +" + xpDelta + " XP, +" + coinsDelta + " Coins awarded."
                        : "Practice attempt recorded! Beat your best score (" + newBest + "%) to earn bonus XP.")
                .student(student)
                .build();
    }

    private List<String> checkAndAwardBadges(Student student, int score) {
        List<String> unlocked = new ArrayList<>();
        long completedLessons = progressRepo.findByStudent_StudentId(student.getStudentId()).stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()) && p.getLesson() != null)
                .map(p -> p.getLesson().getLessonId())
                .distinct()
                .count();

        if (completedLessons >= 1 && awardBadgeIfEligible(student, "Beginner")) {
            unlocked.add("Beginner");
        }
        if (score == 100 && awardBadgeIfEligible(student, "Perfect Score")) {
            unlocked.add("Perfect Score");
        }
        if (completedLessons >= 10 && awardBadgeIfEligible(student, "Learning Champion")) {
            unlocked.add("Learning Champion");
        }
        if ((student.getXp() != null ? student.getXp() : 0) >= 500 && awardBadgeIfEligible(student, "Quiz Master")) {
            unlocked.add("Quiz Master");
        }
        return unlocked;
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
            notificationService.send(
                    student.getEmail(),
                    "STUDENT",
                    "🏅 Badge Earned: " + badgeName + "!",
                    badge.getDescription() != null ? badge.getDescription() : "Keep up the great learning!",
                    "BADGE_EARNED",
                    "/student/rewards"
            );
            return true;
        }).orElse(false);
    }

    private boolean isAnswerCorrect(String expected, String submitted) {
        if (expected == null || submitted == null) return false;
        return expected.trim().equalsIgnoreCase(submitted.trim());
    }

    private int clampXp(Integer raw) {
        int val = raw != null ? raw : 10;
        return Math.max(MIN_QUESTION_XP, Math.min(MAX_QUESTION_XP, val));
    }

    private int clampDuration(Integer rawSeconds) {
        if (rawSeconds == null || rawSeconds <= 0) return 30;
        return Math.min(7200, rawSeconds);
    }

    private String serializeAnswers(List<SubmittedAnswerDto> answers) {
        try {
            return objectMapper.writeValueAsString(answers != null ? answers : List.of());
        } catch (Exception e) {
            log.warn("Could not serialize submitted answers", e);
            return "[]";
        }
    }
}
