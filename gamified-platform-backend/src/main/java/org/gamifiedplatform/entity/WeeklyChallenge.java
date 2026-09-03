package org.gamifiedplatform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "weekly_challenge")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WeeklyChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long challengeId;

    @Column(unique = true, nullable = false)
    private String challengeCode;

    private String title;
    private String description;
    private String icon;

    private String challengeType; // COMPLETE_LESSONS, WIN_GAMES_HIGH_SCORE, EARN_XP_WEEKLY
    private Integer targetCount;

    @Builder.Default
    private Integer xpReward = 200;

    @Builder.Default
    private Integer coinsReward = 60;

    private String badgeReward; // Optional badge name

    private LocalDate startDate;
    private LocalDate endDate;
}
