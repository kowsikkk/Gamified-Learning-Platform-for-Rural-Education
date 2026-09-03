package org.gamifiedplatform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.gamifiedplatform.entity.GameType;

@Data
public class LessonRequest {

    @NotBlank
    private String title;

    private String description;
    private String videoUrl;
    private GameType gameType = GameType.BALLOON_POP;
    private Long courseId;
}
