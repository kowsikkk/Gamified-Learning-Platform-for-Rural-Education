package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmittedAnswerDto {
    private Long questionId;
    private String selectedAnswer;
}
