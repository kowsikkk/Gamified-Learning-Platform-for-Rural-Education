package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_weekly_challenge")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentWeeklyChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne
    @JoinColumn(name = "challenge_id", nullable = false)
    private WeeklyChallenge challenge;

    private LocalDate weekStartDate;

    @Builder.Default
    private Integer currentCount = 0;

    @Builder.Default
    private Boolean completed = false;

    @Builder.Default
    private Boolean claimed = false;

    private LocalDateTime claimedAt;
}
