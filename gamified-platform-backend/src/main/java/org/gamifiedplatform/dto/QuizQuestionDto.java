package org.gamifiedplatform.dto;

import lombok.*;

/**
 * Online quiz question DTO that omits correctAnswer so answers cannot be read before submission.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuizQuestionDto {
    private Long quizId;
    private String question;
    private String option1;
    private String option2;
    private String option3;
    private String option4;
    private Integer xpReward;
    private String contentVersion;
}
