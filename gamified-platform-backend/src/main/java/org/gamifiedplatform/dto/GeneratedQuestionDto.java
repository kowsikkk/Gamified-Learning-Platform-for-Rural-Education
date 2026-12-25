package org.gamifiedplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeneratedQuestionDto {
    private String question;
    private String option1;
    private String option2;
    private String option3;
    private String option4;
    private String correctAnswer;
    private String explanation;
    private String questionType; // MCQ, TRUE_FALSE, FILL_IN_BLANK, SHORT_ANSWER
    private String difficulty;
    private String provider;
    @Builder.Default
    private boolean fallbackUsed = false;
    private String fallbackReason;
    @Builder.Default
    private boolean schemaValidated = false;
    @Builder.Default
    private Integer xpReward = 20;
}
