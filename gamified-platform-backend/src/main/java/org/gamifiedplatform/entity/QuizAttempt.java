package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "quiz_attempt", indexes = {
    @Index(name = "idx_qa_attempt_id", columnList = "attemptId", unique = true),
    @Index(name = "idx_qa_student_lesson", columnList = "student_id, lesson_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuizAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String attemptId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne(optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    @JsonIgnoreProperties({"quizzes", "course"})
    private Lesson lesson;

    @Column(length = 64)
    private String contentVersion;

    /** ONLINE or OFFLINE_SYNC */
    @Column(nullable = false, length = 24)
    private String source;

    /** SYNCED, CONFLICT_SERVER_WON, DUPLICATE_IGNORED, REJECTED */
    @Column(nullable = false, length = 32)
    private String status;

    private Integer scorePercentage;
    private Integer correctAnswers;
    private Integer totalQuestions;
    private Integer xpCalculated;
    private Integer xpAwarded;
    private Integer coinsCalculated;
    private Integer coinsAwarded;
    private Integer timeSpentSeconds;

    @Column(columnDefinition = "TEXT")
    private String submittedAnswersJson;

    private LocalDateTime completedAt;

    @Builder.Default
    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
