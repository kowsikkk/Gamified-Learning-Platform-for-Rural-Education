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
public class StoryResponseDto {
    private String title;
    private List<String> characters;
    private String storyText;
    private String learningObjective;
    private List<String> examples;
    private String moral;
    private String summary;
    private String classLevel;
    private String language;
    private String provider;
    @Builder.Default
    private boolean fallbackUsed = false;
    private String fallbackReason;
    @Builder.Default
    private boolean schemaValidated = false;
}
