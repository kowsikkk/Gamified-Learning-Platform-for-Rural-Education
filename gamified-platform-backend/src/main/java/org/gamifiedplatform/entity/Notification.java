package org.gamifiedplatform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notification")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String recipientEmail;

    private String recipientRole; // STUDENT, TEACHER, PARENT, ADMIN

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String message;

    private String type; // LEVEL_UP, BADGE_EARNED, ACHIEVEMENT, MISSION_COMPLETED, CERTIFICATE, ASSIGNMENT, TEACHER_MESSAGE, PARENT_ALERT

    @Builder.Default
    private Boolean isRead = false;

    private String linkUrl;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
