package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuizSubmitRequest {
    private String attemptId;
    private Long lessonId;
    private String contentVersion;
    private List<SubmittedAnswerDto> answers;
    private Integer timeSpentSeconds;

    // Deprecated client fields (ignored by server-authoritative scoring)
    private Integer score;
    private Integer xpEarned;
    private Integer coinsEarned;
    private Integer totalQuestions;
    private Integer correctAnswers;
}
