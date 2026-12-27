package org.gamifiedplatform.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.config.SecurityConfig;
import org.gamifiedplatform.dto.CertificateVerifyResponseDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CertificateService {

    private final CertificateRepository certificateRepo;
    private final CourseRepository courseRepo;
    private final ProgressRepository progressRepo;
    private final NotificationService notificationService;

    @Value("${app.frontend-url:" + SecurityConfig.DEFAULT_PRODUCTION_FRONTEND_ORIGIN + "}")
    private String frontendUrl;

    @Transactional
    public Certificate generateCertificateIfEligible(Student student, Long courseId) {
        Course course = courseRepo.findById(courseId)
                .orElseThrow(() -> new RuntimeException("Course not found"));

        List<Lesson> lessons = course.getLessons();
        if (lessons == null || lessons.isEmpty()) {
            throw new RuntimeException("Course has no lessons");
        }

        // Check if student completed 100% of lessons in this course
        List<Progress> progressList = progressRepo.findByStudent_StudentId(student.getStudentId());
        long completedCount = lessons.stream().filter(l ->
                progressList.stream().anyMatch(p -> p.getLesson().getLessonId().equals(l.getLessonId()) && "COMPLETED".equals(p.getStatus()))
        ).count();

        if (completedCount < lessons.size()) {
            throw new RuntimeException("Course not yet 100% completed. " + completedCount + "/" + lessons.size() + " lessons finished.");
        }

        // Calculate average score
        int totalScore = 0;
        int count = 0;
        for (Lesson l : lessons) {
            for (Progress p : progressList) {
                if (p.getLesson().getLessonId().equals(l.getLessonId()) && "COMPLETED".equals(p.getStatus())) {
                    totalScore += (p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0));
                    count++;
                    break;
                }
            }
        }
        int avgScore = count > 0 ? (totalScore / count) : 100;

        return certificateRepo.findByStudent_StudentIdAndCourse_CourseId(student.getStudentId(), courseId)
                .orElseGet(() -> {
                    String certNum = "CERT-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                    String verifyCode = "VER-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

                    Certificate cert = Certificate.builder()
                            .certificateNumber(certNum)
                            .student(student)
                            .course(course)
                            .studentName(student.getName())
                            .courseTitle(course.getTitle())
                            .teacherName(course.getTeacher() != null ? course.getTeacher().getName() : "Rural Education Board")
                            .scorePercentage(avgScore)
                            .issueDate(LocalDate.now())
                            .verificationCode(verifyCode)
                            .build();

                    Certificate saved = certificateRepo.save(cert);

                    notificationService.send(
                            student.getEmail(),
                            "STUDENT",
                            "📜 Certificate Issued!",
                            "Congratulations! You completed " + course.getTitle() + " and earned your official certificate!",
                            "CERTIFICATE",
                            "/student/courses"
                    );

                    return saved;
                });
    }

    public Certificate getCertificateForCourse(Long studentId, Long courseId) {
        return certificateRepo.findByStudent_StudentIdAndCourse_CourseId(studentId, courseId).orElse(null);
    }

    public List<Certificate> getStudentCertificates(Long studentId) {
        return certificateRepo.findByStudent_StudentId(studentId);
    }

    public CertificateVerifyResponseDto verifyCertificate(String codeOrNum) {
        Certificate cert = certificateRepo.findByCertificateNumber(codeOrNum)
                .or(() -> certificateRepo.findByVerificationCode(codeOrNum))
                .orElse(null);

        if (cert == null) {
            return CertificateVerifyResponseDto.builder()
                    .valid(false)
                    .verificationStatus("INVALID")
                    .message("No authentic certificate found matching identifier: " + codeOrNum)
                    .build();
        }

        return CertificateVerifyResponseDto.builder()
                .valid(true)
                .certificateNumber(cert.getCertificateNumber())
                .studentName(cert.getStudentName())
                .courseTitle(cert.getCourseTitle())
                .teacherName(cert.getTeacherName())
                .scorePercentage(cert.getScorePercentage())
                .issueDate(cert.getIssueDate())
                .verificationStatus("AUTHENTIC_VERIFIED")
                .message("Official Certificate issued by Gamified Learning Platform for Rural Education")
                .build();
    }

    public String buildVerificationUrl(String verificationCode) {
        String base = (frontendUrl == null || frontendUrl.isBlank())
                ? SecurityConfig.DEFAULT_PRODUCTION_FRONTEND_ORIGIN
                : frontendUrl.trim().replaceAll("/+$", "");
        return base + "/verify-certificate/" + verificationCode;
    }

    public byte[] generateQrCodePng(String verificationCode, int size) throws Exception {
        String verifyUrl = buildVerificationUrl(verificationCode);
        QRCodeWriter qrWriter = new QRCodeWriter();
        BitMatrix bitMatrix = qrWriter.encode(verifyUrl, BarcodeFormat.QR_CODE, size, size);
        ByteArrayOutputStream qrStream = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(bitMatrix, "PNG", qrStream);
        return qrStream.toByteArray();
    }

    public byte[] generateCertificatePdf(Certificate cert) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
        PdfWriter writer = PdfWriter.getInstance(document, baos);
        document.open();

        // Background decorative border
        PdfContentByte cb = writer.getDirectContent();
        cb.setRGBColorStroke(26, 86, 219); // Royal blue
        cb.setLineWidth(5);
        cb.rectangle(20, 20, PageSize.A4.rotate().getWidth() - 40, PageSize.A4.rotate().getHeight() - 40);
        cb.stroke();

        cb.setRGBColorStroke(217, 119, 6); // Gold inner border
        cb.setLineWidth(1.5f);
        cb.rectangle(26, 26, PageSize.A4.rotate().getWidth() - 52, PageSize.A4.rotate().getHeight() - 52);
        cb.stroke();

        // Fonts
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 28, Font.BOLD, new Color(26, 54, 93));
        Font subTitleFont = FontFactory.getFont(FontFactory.HELVETICA, 13, Font.ITALIC, new Color(100, 116, 139));
        Font nameFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 26, Font.BOLD, new Color(37, 99, 235));
        Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 13, Font.NORMAL, new Color(30, 41, 59));
        Font boldBody = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, Font.BOLD, new Color(15, 23, 42));
        Font metaFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Font.NORMAL, new Color(100, 116, 139));

        Paragraph pHeader = new Paragraph("GAMIFIED LEARNING PLATFORM FOR RURAL EDUCATION", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Font.BOLD, new Color(217, 119, 6)));
        pHeader.setAlignment(Element.ALIGN_CENTER);
        document.add(pHeader);

        Paragraph pTitle = new Paragraph("CERTIFICATE OF COMPLETION", titleFont);
        pTitle.setAlignment(Element.ALIGN_CENTER);
        pTitle.setSpacingBefore(10);
        document.add(pTitle);

        Paragraph pSubtitle = new Paragraph("This is proudly presented to", subTitleFont);
        pSubtitle.setAlignment(Element.ALIGN_CENTER);
        pSubtitle.setSpacingBefore(12);
        document.add(pSubtitle);

        Paragraph pName = new Paragraph(cert.getStudentName(), nameFont);
        pName.setAlignment(Element.ALIGN_CENTER);
        pName.setSpacingBefore(10);
        pName.setSpacingAfter(10);
        document.add(pName);

        Paragraph pBody = new Paragraph("for outstanding performance and successful 100% completion of the subject course", bodyFont);
        pBody.setAlignment(Element.ALIGN_CENTER);
        document.add(pBody);

        Paragraph pCourse = new Paragraph(cert.getCourseTitle(), boldBody);
        pCourse.setAlignment(Element.ALIGN_CENTER);
        pCourse.setSpacingBefore(8);
        document.add(pCourse);

        Paragraph pScore = new Paragraph("Achieving an Academic Mastery Score of " + cert.getScorePercentage() + "%", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(16, 185, 129)));
        pScore.setAlignment(Element.ALIGN_CENTER);
        pScore.setSpacingBefore(6);
        document.add(pScore);

        // QR Code generation using configurable frontend verification URL
        byte[] qrBytes = generateQrCodePng(cert.getVerificationCode(), 90);
        Image qrImage = Image.getInstance(qrBytes);
        qrImage.setAlignment(Element.ALIGN_CENTER);

        // Footer table with Signatures & QR Code
        com.lowagie.text.pdf.PdfPTable footerTable = new com.lowagie.text.pdf.PdfPTable(3);
        footerTable.setWidthPercentage(100);
        footerTable.setWidths(new float[]{35f, 30f, 35f});

        com.lowagie.text.pdf.PdfPCell leftCell = new com.lowagie.text.pdf.PdfPCell();
        leftCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        leftCell.addElement(new Paragraph("Issued: " + cert.getIssueDate().format(DateTimeFormatter.ofPattern("dd MMMM yyyy")), metaFont));
        leftCell.addElement(new Paragraph("Cert No: " + cert.getCertificateNumber(), metaFont));
        leftCell.addElement(new Paragraph("Verification: " + cert.getVerificationCode(), metaFont));

        com.lowagie.text.pdf.PdfPCell centerCell = new com.lowagie.text.pdf.PdfPCell();
        centerCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        centerCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        centerCell.addElement(qrImage);
        Paragraph pScan = new Paragraph("Scan to Verify", metaFont);
        pScan.setAlignment(Element.ALIGN_CENTER);
        centerCell.addElement(pScan);

        com.lowagie.text.pdf.PdfPCell rightCell = new com.lowagie.text.pdf.PdfPCell();
        rightCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph pSigLine = new Paragraph("__________________________", metaFont);
        pSigLine.setAlignment(Element.ALIGN_RIGHT);
        Paragraph pTeacher = new Paragraph(cert.getTeacherName(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(15, 23, 42)));
        pTeacher.setAlignment(Element.ALIGN_RIGHT);
        Paragraph pBoard = new Paragraph("Instructor / Rural Education Board", metaFont);
        pBoard.setAlignment(Element.ALIGN_RIGHT);
        rightCell.addElement(pSigLine);
        rightCell.addElement(pTeacher);
        rightCell.addElement(pBoard);

        footerTable.addCell(leftCell);
        footerTable.addCell(centerCell);
        footerTable.addCell(rightCell);
        footerTable.setSpacingBefore(20);

        document.add(footerTable);

        document.close();
        return baos.toByteArray();
    }
}
