package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reward_transaction", indexes = {
    @Index(name = "idx_rt_idempotency_key", columnList = "idempotencyKey", unique = true),
    @Index(name = "idx_rt_student_id", columnList = "student_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String idempotencyKey;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    /** QUIZ_ATTEMPT, OFFLINE_SYNC, STREAK, DAILY_MISSION, WEEKLY_CHALLENGE, ACHIEVEMENT, SHOP_PURCHASE */
    @Column(nullable = false, length = 40)
    private String sourceType;

    @Column(length = 100)
    private String sourceId;

    @Column(nullable = false)
    private Integer xpDelta;

    @Column(nullable = false)
    private Integer coinsDelta;

    @Column(length = 255)
    private String reason;

    @Builder.Default
    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
