package org.gamifiedplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuestionGenerateRequestDto {
    private String topic;
    private String difficulty; // "EASY", "MEDIUM", "HARD"
    private String studentClass; // "1", "2", ... "8"
    @Builder.Default
    private Integer numberOfQuestions = 5;
    @Builder.Default
    private String questionType = "MCQ"; // "MCQ", "TRUE_FALSE", "FILL_IN_BLANK", "SHORT_ANSWER"
    private Long lessonId;
    private String subject;
    @Builder.Default
    private String language = "en"; // "en" or "ta"
}
