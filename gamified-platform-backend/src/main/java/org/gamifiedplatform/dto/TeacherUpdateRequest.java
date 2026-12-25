package org.gamifiedplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Update payload for teachers where password is optional.
 */
@Data
public class TeacherUpdateRequest {
    @NotBlank(message = "Name is required")
    private String name;

    private String subject;

    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;
}
