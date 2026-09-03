package org.gamifiedplatform.dto;

import lombok.*;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CertificateVerifyResponseDto {
    private boolean valid;
    private String certificateNumber;
    private String studentName;
    private String courseTitle;
    private String teacherName;
    private Integer scorePercentage;
    private LocalDate issueDate;
    private String verificationStatus;
    private String message;
}
