package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_daily_mission")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentDailyMission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    @JsonIgnoreProperties({"password", "parent", "role", "createdAt"})
    private Student student;

    @ManyToOne
    @JoinColumn(name = "mission_id", nullable = false)
    private DailyMission mission;

    private LocalDate missionDate;

    @Builder.Default
    private Integer currentCount = 0;

    @Builder.Default
    private Boolean completed = false;

    @Builder.Default
    private Boolean claimed = false;

    private LocalDateTime claimedAt;
}
