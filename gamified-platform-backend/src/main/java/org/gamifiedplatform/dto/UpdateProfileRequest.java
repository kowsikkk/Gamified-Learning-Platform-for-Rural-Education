package org.gamifiedplatform.dto;

import lombok.Data;

@Data
public class UpdateProfileRequest {
    private String name;
    private String school;
    private String studentClass;
    private String village;
    private String subject; // for teacher
    private String mobile;  // for parent
}
