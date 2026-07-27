package org.gamifiedplatform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class QuizRequest {

    @NotBlank
    private String question;

    private String option1;
    private String option2;
    private String option3;
    private String option4;

    @NotBlank
    private String correctAnswer;

    private Integer xpReward;
    private Long lessonId;
}
