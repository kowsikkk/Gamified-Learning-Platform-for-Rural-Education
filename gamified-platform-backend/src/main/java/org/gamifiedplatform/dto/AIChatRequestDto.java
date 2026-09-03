package org.gamifiedplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AIChatRequestDto {
    private Long lessonId;
    private String question;
    private String studentClass;
    private String subject;
    private String chapter;
    private String currentTask;
    private String gameType;
    private List<String> currentQuestions;
    private String language; // "en" or "ta"
}
