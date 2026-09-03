package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncProgressItemDto {
    private String clientSyncId;
    private Long lessonId;
    private Integer score;
    private Integer xpEarned;
    private Integer coinsEarned;
    private Integer totalQuestions;
    private Integer correctAnswers;
    private Integer timeSpentSeconds;
    private String completedAtIso;
}
