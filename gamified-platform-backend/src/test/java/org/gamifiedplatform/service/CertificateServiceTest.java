package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.CertificateVerifyResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CertificateServiceTest {

    @Mock private CertificateRepository certificateRepo;
    @Mock private CourseRepository courseRepo;
    @Mock private ProgressRepository progressRepo;
    @Mock private NotificationService notificationService;

    @InjectMocks private CertificateService certificateService;

    @Test
    void generateCertificate_RejectsIncompleteCourse() {
        Student s = Student.builder().studentId(1L).name("Diya").email("diya@edu.in").build();
        Lesson l1 = Lesson.builder().lessonId(1L).title("L1").build();
        Lesson l2 = Lesson.builder().lessonId(2L).title("L2").build();
        Course c = Course.builder().courseId(10L).title("Math").lessons(List.of(l1, l2)).build();

        when(courseRepo.findById(10L)).thenReturn(Optional.of(c));
        when(progressRepo.findByStudent_StudentId(1L)).thenReturn(List.of(
                Progress.builder().lesson(l1).status("COMPLETED").bestScore(90).build()
        ));

        assertThrows(RuntimeException.class, () -> certificateService.generateCertificateIfEligible(s, 10L));
    }

    @Test
    void generatePdfAndQr_ProducesNonEmptyBytes() throws Exception {
        ReflectionTestUtils.setField(certificateService, "frontendUrl", "http://localhost:3000");
        Certificate cert = Certificate.builder()
                .certificateNumber("CERT-2026-ABCDEF12")
                .verificationCode("VER-123456789ABC")
                .studentName("Diya")
                .courseTitle("Mathematics")
                .teacherName("Meena")
                .scorePercentage(92)
                .issueDate(LocalDate.now())
                .build();

        byte[] pdf = certificateService.generateCertificatePdf(cert);
        byte[] qr = certificateService.generateQrCodePng(cert.getVerificationCode(), 200);

        assertTrue(pdf.length > 500);
        assertTrue(qr.length > 100);

        when(certificateRepo.findByCertificateNumber("VER-123456789ABC")).thenReturn(Optional.empty());
        when(certificateRepo.findByVerificationCode("VER-123456789ABC")).thenReturn(Optional.of(cert));
        CertificateVerifyResponseDto verify = certificateService.verifyCertificate("VER-123456789ABC");
        assertTrue(verify.isValid());
        assertEquals("AUTHENTIC_VERIFIED", verify.getVerificationStatus());
        assertEquals("Diya", verify.getStudentName());
    }
}
