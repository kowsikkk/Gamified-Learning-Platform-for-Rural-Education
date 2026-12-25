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
    // Probabilistic Bayesian Knowledge Tracing (BKT) fields
    @Builder.Default
    private String algorithm = "BKT";
    private String topicKey;
    private Double masteryProbability; // P(L_t) in [0, 1]
    private Double pInit;              // P(L_0)
    private Double pLearn;             // P(T)
    private Double pGuess;             // P(G)
    private Double pSlip;              // P(S)
    private Integer observationCount;
    private String parameterSource;    // CONFIGURED_PRIOR (initial assumption, not corpus-fitted)
}
