package org.gamifiedplatform.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "daily_mission")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyMission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long missionId;

    @Column(unique = true, nullable = false)
    private String missionCode;

    private String title;
    private String description;
    private String icon;

    private String missionType; // COMPLETE_LESSON, WIN_GAMES, EARN_XP, MATH_LESSON, PERFECT_QUIZ
    private Integer targetCount;

    @Builder.Default
    private Integer xpReward = 40;

    @Builder.Default
    private Integer coinsReward = 15;
}
