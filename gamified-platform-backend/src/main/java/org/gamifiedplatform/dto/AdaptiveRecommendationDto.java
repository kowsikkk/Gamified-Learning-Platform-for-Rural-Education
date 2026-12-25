package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdaptiveRecommendationDto {
    private Long lessonId;
    private String lessonTitle;
    private String currentDifficulty;
    private String recommendedDifficulty; // EASY, MEDIUM, HARD
    private String action; // START_FOUNDATION, PRACTICE_EASIER, MAINTAIN_AND_REVISE, ADVANCE_CHALLENGE
    private double recentAccuracy;
    private int attemptCount;
    private double scoreVariance;
    private boolean masteryAchieved;
    private String explanation;
    private List<Map<String, Object>> alternativePractice;
}
