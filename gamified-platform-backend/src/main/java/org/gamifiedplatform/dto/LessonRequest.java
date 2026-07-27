package org.gamifiedplatform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LessonRequest {

    @NotBlank
    private String title;

    private String description;
    private String videoUrl;
    private Long courseId;
}
