package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_inventory")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne
    @JoinColumn(name = "item_id", nullable = false)
    private ShopItem item;

    @Builder.Default
    private LocalDateTime purchasedAt = LocalDateTime.now();

    @Builder.Default
    private Boolean isEquipped = false;
}
