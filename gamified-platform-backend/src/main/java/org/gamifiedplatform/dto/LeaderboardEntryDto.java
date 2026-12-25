package org.gamifiedplatform.dto;

import lombok.*;

/**
 * Privacy-safe leaderboard projection. Never exposes email, passwords, school, village,
 * or parent contact information.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaderboardEntryDto {
    private int rank;
    private String displayName;
    private int xp;
    private int level;
    private String avatar;
    private String profileFrame;
}
