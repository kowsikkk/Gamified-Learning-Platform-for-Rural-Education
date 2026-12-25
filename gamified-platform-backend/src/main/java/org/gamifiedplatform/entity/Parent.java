package org.gamifiedplatform.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "parent")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Parent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long parentId;

    private String name;

    @Column(unique = true)
    private String email;

    @JsonIgnore
    private String password;

    private String mobile;
    private String relationship;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.PARENT;

    @Builder.Default
    private Boolean accountActivated = true;

    @Builder.Default
    private Boolean emailVerified = true;
}
