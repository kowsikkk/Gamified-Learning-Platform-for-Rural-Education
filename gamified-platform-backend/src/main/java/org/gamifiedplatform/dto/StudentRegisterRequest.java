package org.gamifiedplatform.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class StudentRegisterRequest {

    @NotBlank
    private String name;

    @Email @NotBlank
    private String email;

    @NotBlank
    private String password;

    @NotBlank
    private String school;

    @NotBlank
    private String studentClass;

    private String village;

    // Parent info
    @NotBlank
    private String parentName;

    @Email @NotBlank
    private String parentEmail;

    @NotBlank
    private String parentMobile;

    private String parentRelationship;
}
