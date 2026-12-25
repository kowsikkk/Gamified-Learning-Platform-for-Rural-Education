package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Probabilistic Bayesian Knowledge Tracing (BKT) mastery state per student and knowledge topic.
 * Stores both the current posterior mastery probability P(L) and the configured BKT prior parameters
 * so evaluations transparently distinguish initial assumptions from data-learned parameters.
 */
@Entity
@Table(name = "student_knowledge_state",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_sks_student_topic", columnNames = {"student_id", "topic_key"})
    },
    indexes = {
        @Index(name = "idx_sks_student", columnList = "student_id"),
        @Index(name = "idx_sks_lesson", columnList = "lesson_id")
    }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentKnowledgeState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    @JsonIgnoreProperties({"quizzes", "course"})
    private Lesson lesson;

    @Column(name = "topic_key", nullable = false, length = 128)
    private String topicKey;

    @Column(name = "subject", length = 128)
    private String subject;

    /** Current estimated probability that the student has mastered the topic: P(L_t). */
    @Column(name = "mastery_probability", nullable = false)
    private Double masteryProbability;

    @Column(name = "p_init", nullable = false)
    private Double pInit;

    @Column(name = "p_learn", nullable = false)
    private Double pLearn;

    @Column(name = "p_guess", nullable = false)
    private Double pGuess;

    @Column(name = "p_slip", nullable = false)
    private Double pSlip;

    @Builder.Default
    @Column(name = "observation_count", nullable = false)
    private Integer observationCount = 0;

    @Builder.Default
    @Column(name = "correct_count", nullable = false)
    private Integer correctCount = 0;

    /** Last quiz_attempt.attempt_id processed (idempotency safeguard against duplicate sync updates). */
    @Column(name = "last_attempt_id", length = 100)
    private String lastAttemptId;

    /** Clearly distinguishes initial configured priors from parameters fitted on real student corpora. */
    @Builder.Default
    @Column(name = "parameter_source", nullable = false, length = 32)
    private String parameterSource = "CONFIGURED_PRIOR";

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
