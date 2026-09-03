package org.gamifiedplatform.dto;

import lombok.*;
import org.gamifiedplatform.entity.Student;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncResponseDto {
    private Student student;
    private int processedCount;
    private int successCount;
    private int conflictCount;
    private Map<String, String> itemStatuses; // clientSyncId -> "SYNCED" / "CONFLICT_SERVER_WON" / "ERROR"
    private List<String> unlockedAchievements;
    private List<String> unlockedBadges;
    private String message;
}
