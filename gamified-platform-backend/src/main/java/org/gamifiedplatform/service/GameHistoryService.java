package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.GameHistoryRepository;
import org.gamifiedplatform.repository.ProgressRepository;
import org.gamifiedplatform.repository.StudentBadgeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    private final GameHistoryRepository historyRepo;
    private final ProgressRepository progressRepo;
    private final StudentBadgeRepository badgeRepo;

    @Transactional
    public GameHistory logGamePlay(Student student, Lesson lesson, GameType gameType, int score, int correct, int total, int xp, int coins, int timeSeconds) {
        GameHistory gh = GameHistory.builder()
                .student(student)
                .lesson(lesson)
                .gameType(gameType)
                .score(score)
                .correctAnswers(correct)
                .totalQuestions(total)
                .xpEarned(xp)
                .coinsEarned(coins)
                .timeSpentSeconds(timeSeconds)
                .playedAt(LocalDateTime.now())
                .build();
        return historyRepo.save(gh);
    }

    public List<GameHistory> getStudentGameHistory(Long studentId) {
        return historyRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
    }

    public Map<String, Object> getGameStats(Long studentId) {
        List<GameHistory> list = historyRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
        if (list.isEmpty()) {
            return Map.of(
                    "totalGamesPlayed", 0,
                    "bestScore", 0,
                    "averageScore", 0,
                    "totalXpEarned", 0,
                    "totalCoinsEarned", 0,
                    "recentGames", Collections.emptyList()
            );
        }

        int totalGames = list.size();
        int bestScore = list.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).max().orElse(0);
        double avgScore = list.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).average().orElse(0.0);
        int totalXp = list.stream().mapToInt(g -> g.getXpEarned() != null ? g.getXpEarned() : 0).sum();
        int totalCoins = list.stream().mapToInt(g -> g.getCoinsEarned() != null ? g.getCoinsEarned() : 0).sum();

        return Map.of(
                "totalGamesPlayed", totalGames,
                "bestScore", bestScore,
                "averageScore", Math.round(avgScore),
                "totalXpEarned", totalXp,
                "totalCoinsEarned", totalCoins,
                "recentGames", list.stream().limit(10).collect(Collectors.toList())
        );
    }

    public List<Map<String, Object>> getLearningHistoryTimeline(Long studentId) {
        List<Map<String, Object>> timeline = new ArrayList<>();

        // Lesson progress items
        List<Progress> progressList = progressRepo.findByStudent_StudentId(studentId);
        for (Progress p : progressList) {
            if ("COMPLETED".equals(p.getStatus())) {
                timeline.add(Map.of(
                        "type", "LESSON_COMPLETED",
                        "title", p.getLesson() != null ? p.getLesson().getTitle() : "Lesson Completed",
                        "details", "Scored " + (p.getScore() != null ? p.getScore() : 0) + "% • +" + (p.getXpAwarded() != null ? p.getXpAwarded() : 0) + " XP",
                        "timestamp", p.getCompletedAt() != null ? p.getCompletedAt().toString() : LocalDateTime.now().toString(),
                        "icon", "📚"
                ));
            }
        }

        // Game history items
        List<GameHistory> games = historyRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
        for (GameHistory g : games) {
            timeline.add(Map.of(
                    "type", "GAME_PLAYED",
                    "title", (g.getGameType() != null ? g.getGameType().name() : "Game") + " Played",
                    "details", "Accuracy " + g.getScore() + "% (" + g.getCorrectAnswers() + "/" + g.getTotalQuestions() + ") • +" + g.getXpEarned() + " XP",
                    "timestamp", g.getPlayedAt() != null ? g.getPlayedAt().toString() : LocalDateTime.now().toString(),
                    "icon", "🎮"
            ));
        }

        // Badges earned
        List<StudentBadge> badges = badgeRepo.findByStudent_StudentId(studentId);
        for (StudentBadge b : badges) {
            timeline.add(Map.of(
                    "type", "BADGE_EARNED",
                    "title", "Badge Unlocked: " + (b.getBadge() != null ? b.getBadge().getBadgeName() : "Badge"),
                    "details", b.getBadge() != null ? b.getBadge().getDescription() : "Achievement milestone",
                    "timestamp", b.getEarnedDate() != null ? b.getEarnedDate().atStartOfDay().toString() : LocalDateTime.now().toString(),
                    "icon", "🏅"
            ));
        }

        // Sort descending by timestamp
        timeline.sort((a, b) -> String.valueOf(b.get("timestamp")).compareTo(String.valueOf(a.get("timestamp"))));
        return timeline;
    }
}
