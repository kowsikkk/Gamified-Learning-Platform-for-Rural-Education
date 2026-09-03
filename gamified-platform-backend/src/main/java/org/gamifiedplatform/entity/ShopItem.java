package org.gamifiedplatform.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_item")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long itemId;

    @Column(unique = true, nullable = false)
    private String itemCode;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private String category; // AVATAR, THEME, FRAME, STICKER

    @Builder.Default
    private Integer priceCoins = 50;

    private String assetValue; // identifier or CSS class / color / emoji
    private String icon;

    @Builder.Default
    private Boolean isDefault = false;
}
