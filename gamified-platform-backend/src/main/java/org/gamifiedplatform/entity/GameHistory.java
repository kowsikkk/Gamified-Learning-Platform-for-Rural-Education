package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_history")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GameHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne
    @JoinColumn(name = "lesson_id")
    @JsonIgnoreProperties({"quizzes", "course"})
    private Lesson lesson;

    @Enumerated(EnumType.STRING)
    private GameType gameType;

    private Integer score;
    private Integer correctAnswers;
    private Integer totalQuestions;
    private Integer xpEarned;
    private Integer coinsEarned;
    private Integer timeSpentSeconds;

    @Builder.Default
    private LocalDateTime playedAt = LocalDateTime.now();
}
