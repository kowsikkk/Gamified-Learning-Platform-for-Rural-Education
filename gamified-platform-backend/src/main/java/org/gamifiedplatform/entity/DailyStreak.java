package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "daily_streak")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyStreak {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "student_id", unique = true, nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @Builder.Default
    private Integer currentStreak = 1;

    @Builder.Default
    private Integer longestStreak = 1;

    private LocalDate lastActivityDate;

    private LocalDate lastBonusClaimedDate;
}
