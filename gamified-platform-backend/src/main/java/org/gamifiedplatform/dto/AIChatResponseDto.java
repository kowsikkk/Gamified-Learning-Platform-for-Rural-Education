package org.gamifiedplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AIChatResponseDto {
    private String answer;
    private List<String> relatedTips;
    private String studentClass;
    private Long lessonId;
    private String language;
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
