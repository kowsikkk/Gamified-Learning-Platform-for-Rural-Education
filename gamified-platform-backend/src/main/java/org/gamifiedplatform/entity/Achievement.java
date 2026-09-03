package org.gamifiedplatform.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "achievement")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Achievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long achievementId;

    @Column(unique = true, nullable = false)
    private String code;

    @Column(nullable = false)
    private String title;

    private String description;
    private String icon;
    private String category; // LESSONS, QUIZZES, STREAK, MASTERY, SHOP, SPECIAL

    @Builder.Default
    private Integer xpReward = 50;

    @Builder.Default
    private Integer coinsReward = 20;

    private String badgeReward; // Optional badge name awarded upon unlock

    private String metricType; // LESSONS_COUNT, PERFECT_SCORE, STREAK_DAYS, TOTAL_XP, CORRECT_ANSWERS, SUBJECT_MATH, SUBJECT_SCIENCE, SUBJECT_ENGLISH
    private Integer targetValue;
}
