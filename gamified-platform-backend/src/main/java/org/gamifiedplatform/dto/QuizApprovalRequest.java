package org.gamifiedplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuizApprovalRequest {

    @NotNull(message = "lessonId is required")
    private Long lessonId;

    @NotEmpty(message = "At least one approved question is required")
    @Valid
    private List<QuizRequest> questions;
}
