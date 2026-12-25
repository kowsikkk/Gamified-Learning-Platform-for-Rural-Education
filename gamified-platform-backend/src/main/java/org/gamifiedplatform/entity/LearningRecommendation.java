package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_recommendation")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "lesson_id")
    @JsonIgnoreProperties({"quizzes", "course"})
    private Lesson lesson;

    @Column(nullable = false)
    private String recommendationType; // NEXT_LESSON, PRACTICE_AGAIN, SUGGESTED_GAME, SUGGESTED_SUBJECT, REVISION_LESSON

    @Column(columnDefinition = "TEXT", nullable = false)
    private String reason;

    private String title;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String suggestedGame;
    private String subject;
    private Integer priority;
    private Double score;
    private Double collaborativeScore;
    @Column(length = 48)
    private String recommendationSource; // HYBRID_CF_WEIGHTED, WEIGHTED_SCORING, RULE_BASED_COLD_START

    @Transient
    @Builder.Default
    private String source = "SERVER";

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
