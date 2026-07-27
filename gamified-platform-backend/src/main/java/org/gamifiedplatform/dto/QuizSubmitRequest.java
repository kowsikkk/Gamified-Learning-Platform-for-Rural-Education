package org.gamifiedplatform.dto;

import lombok.Data;

@Data
public class QuizSubmitRequest {
    private Long lessonId;
    private Integer score;
    private Integer xpEarned;
    private Integer coinsEarned;
    private Integer totalQuestions;
    private Integer correctAnswers;
}
