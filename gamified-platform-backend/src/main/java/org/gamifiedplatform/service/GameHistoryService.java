package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    private final GameHistoryRepository gameHistoryRepo;
    private final ProgressRepository progressRepo;
    private final StudentBadgeRepository studentBadgeRepo;

    public GameHistory logGamePlay(Student student, Lesson lesson, GameType gameType,
                                   int score, int correctAnswers, int totalQuestions,
                                   int xpEarned, int coinsEarned, int timeSpentSeconds) {
        GameHistory history = GameHistory.builder()
                .student(student)
                .lesson(lesson)
                .gameType(gameType != null ? gameType : GameType.BALLOON_POP)
                .score(score)
                .correctAnswers(correctAnswers)
                .totalQuestions(totalQuestions)
                .xpEarned(xpEarned)
                .coinsEarned(coinsEarned)
                .timeSpentSeconds(timeSpentSeconds)
                .playedAt(LocalDateTime.now())
                .build();
        return gameHistoryRepo.save(history);
    }

    public List<GameHistory> getStudentGameHistory(Long studentId) {
        return gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
    }

    public Map<String, Object> getGameStats(Long studentId) {
        List<GameHistory> list = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
        int totalGames = list.size();
        int bestScore = list.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).max().orElse(0);
        double avgScore = list.stream().mapToInt(g -> g.getScore() != null ? g.getScore() : 0).average().orElse(0.0);
        int totalXp = list.stream().mapToInt(g -> g.getXpEarned() != null ? g.getXpEarned() : 0).sum();
        int totalCoins = list.stream().mapToInt(g -> g.getCoinsEarned() != null ? g.getCoinsEarned() : 0).sum();
        int totalTime = list.stream().mapToInt(g -> g.getTimeSpentSeconds() != null ? g.getTimeSpentSeconds() : 0).sum();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalGamesPlayed", totalGames);
        stats.put("bestScore", bestScore);
        stats.put("averageScore", Math.round(avgScore * 10.0) / 10.0);
        stats.put("totalXpEarned", totalXp);
        stats.put("totalCoinsEarned", totalCoins);
        stats.put("totalTimeSpentSeconds", totalTime);
        stats.put("recentGames", list.stream().limit(10).toList());
        return stats;
    }

    public List<Map<String, Object>> getLearningHistoryTimeline(Long studentId) {
        List<Map<String, Object>> timeline = new ArrayList<>();

        List<Progress> progressList = progressRepo.findByStudent_StudentId(studentId);
        for (Progress p : progressList) {
            if ("COMPLETED".equals(p.getStatus()) && p.getLesson() != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("type", "LESSON_COMPLETED");
                item.put("title", p.getLesson().getTitle() != null ? p.getLesson().getTitle() : "Lesson Completed");
                item.put("subject", p.getLesson().getCourse() != null && p.getLesson().getCourse().getTitle() != null
                        ? p.getLesson().getCourse().getTitle() : "General");
                int sc = p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0);
                int xp = p.getXpAwarded() != null ? p.getXpAwarded() : 0;
                item.put("score", sc);
                item.put("xp", xp);
                item.put("details", "Scored " + sc + "% • +" + xp + " XP");
                item.put("icon", "📖");
                item.put("timestamp", p.getCompletedAt() != null ? p.getCompletedAt().toString() : LocalDateTime.now().toString());
                timeline.add(item);
            }
        }

        List<GameHistory> games = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);
        for (GameHistory g : games) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "GAME_PLAYED");
            item.put("title", (g.getGameType() != null ? g.getGameType().name() : "Game") + " Played");
            item.put("subject", g.getLesson() != null && g.getLesson().getTitle() != null ? g.getLesson().getTitle() : "Practice");
            int sc = g.getScore() != null ? g.getScore() : 0;
            int xp = g.getXpEarned() != null ? g.getXpEarned() : 0;
            item.put("score", sc);
            item.put("xp", xp);
            item.put("details", "Accuracy " + sc + "% (" + (g.getCorrectAnswers() != null ? g.getCorrectAnswers() : 0) + "/" + (g.getTotalQuestions() != null ? g.getTotalQuestions() : 0) + ") • +" + xp + " XP");
            item.put("icon", "🎮");
            item.put("timestamp", g.getPlayedAt() != null ? g.getPlayedAt().toString() : LocalDateTime.now().toString());
            timeline.add(item);
        }

        List<StudentBadge> badges = studentBadgeRepo.findByStudent_StudentId(studentId);
        for (StudentBadge sb : badges) {
            if (sb.getBadge() == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "BADGE_EARNED");
            item.put("title", "Badge Unlocked: " + (sb.getBadge().getBadgeName() != null ? sb.getBadge().getBadgeName() : "Badge"));
            item.put("subject", sb.getBadge().getDescription() != null ? sb.getBadge().getDescription() : "");
            item.put("details", sb.getBadge().getDescription() != null ? sb.getBadge().getDescription() : "Achievement milestone");
            item.put("score", 100);
            item.put("xp", 0);
            item.put("icon", sb.getBadge().getImage() != null ? sb.getBadge().getImage() : "🏅");
            item.put("timestamp", sb.getEarnedDate() != null ? sb.getEarnedDate().atStartOfDay().toString() : LocalDateTime.now().toString());
            timeline.add(item);
        }

        timeline.sort((a, b) -> String.valueOf(b.get("timestamp")).compareTo(String.valueOf(a.get("timestamp"))));
        return timeline;
    }
}
