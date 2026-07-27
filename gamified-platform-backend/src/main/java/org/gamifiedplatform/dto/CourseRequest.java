package org.gamifiedplatform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CourseRequest {

    @NotBlank
    private String title;

    private String description;
    private String difficulty;
    private Integer grade;
}
