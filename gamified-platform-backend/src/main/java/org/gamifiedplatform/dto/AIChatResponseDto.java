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
    private String provider;
    @Builder.Default
    private boolean fallbackUsed = false;
    private String fallbackReason;
    @Builder.Default
    private boolean contextGrounded = false;
    private String embeddingProvider;
    private String retrievalMode; // SEMANTIC_EMBEDDING, LOCAL_TFIDF_LEXICAL, CONTEXT_GUARD_NO_MATCH
    private List<RetrievedPassageDto> matchedPassages;
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
