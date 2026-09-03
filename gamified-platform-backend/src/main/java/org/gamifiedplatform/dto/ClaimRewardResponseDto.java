package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClaimRewardResponseDto {
    private boolean success;
    private String message;
    private Integer xpAdded;
    private Integer coinsAdded;
    private Integer totalXp;
    private Integer totalCoins;
    private Integer newLevel;
    private String badgeAwarded;
}
