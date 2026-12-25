package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "student")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long studentId;

    private String name;

    @Column(unique = true)
    private String email;

    @JsonIgnore
    private String password;

    private String studentClass;
    private String school;
    private String village;

    @Builder.Default
    private Integer level = 1;

    @Builder.Default
    private Integer xp = 0;

    @Builder.Default
    private Integer coins = 0;

    @ManyToOne(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinColumn(name = "parent_id")
    @JsonIgnoreProperties({"password"})
    private Parent parent;

    private String pendingParentEmail;

    @Builder.Default
    private Boolean parentLinkVerified = false;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.STUDENT;

    @Builder.Default
    private String avatar = "boy";

    @Builder.Default
    private String theme = "default";

    @Builder.Default
    private String profileFrame = "none";

    private java.time.LocalDate lastActiveDate;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
