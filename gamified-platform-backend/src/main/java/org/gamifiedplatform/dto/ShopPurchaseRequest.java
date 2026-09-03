package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopPurchaseRequest {
    private Long itemId;
}
