package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncProgressItemDto {
    private String clientSyncId;
    private Long lessonId;
    private String contentVersion;
    private List<SubmittedAnswerDto> answers;
    private Integer timeSpentSeconds;
    private String completedAtIso;

    // Provisional client fields (never trusted as authoritative for official rewards)
    private Integer score;
    private Integer xpEarned;
    private Integer coinsEarned;
    private Integer totalQuestions;
    private Integer correctAnswers;
}
