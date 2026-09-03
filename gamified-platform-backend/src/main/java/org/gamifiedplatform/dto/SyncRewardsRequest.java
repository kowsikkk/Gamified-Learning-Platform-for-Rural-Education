package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncRewardsRequest {
    private Integer offlineXp;
    private Integer offlineCoins;
    private String reason;
}
