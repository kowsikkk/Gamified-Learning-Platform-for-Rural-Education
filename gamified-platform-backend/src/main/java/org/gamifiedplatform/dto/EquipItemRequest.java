package org.gamifiedplatform.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EquipItemRequest {
    private Long itemId;
    private String category; // AVATAR, THEME, FRAME
}
