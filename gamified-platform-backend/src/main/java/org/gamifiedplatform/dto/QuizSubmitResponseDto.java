package org.gamifiedplatform.dto;

import lombok.*;
import org.gamifiedplatform.entity.Student;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuizSubmitResponseDto {
    private String attemptId;
    private String status; // SYNCED, DUPLICATE_IGNORED, CONFLICT_SERVER_WON
    private boolean duplicate;
    private int scorePercentage;
    private int correctAnswers;
    private int totalQuestions;
    private int xpCalculated;
    private int xpAwarded;
    private int coinsCalculated;
    private int coinsAwarded;
    private int totalXp;
    private int totalCoins;
    private int level;
    private List<String> unlockedBadges;
    private List<String> unlockedAchievements;
    private String message;
    private Student student;
}
