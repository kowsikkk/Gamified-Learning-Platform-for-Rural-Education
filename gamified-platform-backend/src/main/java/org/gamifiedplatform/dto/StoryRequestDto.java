package org.gamifiedplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoryRequestDto {
    private Long lessonId;
    private String topic;
    private String studentClass; // "1", "2", ... "8"
    private String language; // "en" or "ta"
    private String style; // "CARTOON", "ADVENTURE", "REAL_WORLD"
}
