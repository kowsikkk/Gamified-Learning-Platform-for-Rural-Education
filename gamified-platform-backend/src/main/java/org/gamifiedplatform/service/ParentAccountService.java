package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ParentActivationRequest;
import org.gamifiedplatform.entity.Parent;
import org.gamifiedplatform.entity.ParentActivationToken;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.ParentActivationTokenRepository;
import org.gamifiedplatform.repository.ParentRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.gamifiedplatform.util.TokenUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ParentAccountService {

    private final ParentActivationTokenRepository tokenRepo;
    private final ParentRepository parentRepo;
    private final StudentRepository studentRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.parent-token.expiry-hours:24}")
    private int expiryHours;

    @Transactional
    public String createActivationToken(Parent parent, Student student, String tokenType) {
        String rawToken = TokenUtil.generateSecureToken();
        ParentActivationToken token = ParentActivationToken.builder()
                .parent(parent)
                .student(student)
                .tokenHash(TokenUtil.sha256(rawToken))
                .tokenType(tokenType)
                .expiresAt(LocalDateTime.now().plusHours(expiryHours))
                .build();
        tokenRepo.save(token);
        return rawToken;
    }

    @Transactional
    public Map<String, Object> activateAccount(ParentActivationRequest req) {
        String hash = TokenUtil.sha256(req.getToken().trim());
        ParentActivationToken token = tokenRepo.findByTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired activation token."));

        if (!"ACTIVATION".equals(token.getTokenType())) {
            throw new IllegalArgumentException("Invalid token type for account activation.");
        }
        if (!token.isUsable()) {
            throw new IllegalArgumentException("Activation token has already been used or expired.");
        }

        Parent parent = token.getParent();
        parent.setPassword(passwordEncoder.encode(req.getPassword()));
        parent.setAccountActivated(true);
        parent.setEmailVerified(true);
        parentRepo.save(parent);

        if (token.getStudent() != null) {
            Student student = token.getStudent();
            student.setParent(parent);
            student.setParentLinkVerified(true);
            student.setPendingParentEmail(null);
            studentRepo.save(student);
        }

        token.setUsedAt(LocalDateTime.now());
        tokenRepo.save(token);

        return Map.of(
                "activated", true,
                "email", parent.getEmail(),
                "message", "Parent account activated successfully. You may now log in."
        );
    }

    @Transactional
    public Map<String, Object> confirmChildLink(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Verification token is required.");
        }
        String hash = TokenUtil.sha256(rawToken.trim());
        ParentActivationToken token = tokenRepo.findByTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired verification token."));

        if (!"LINK_CHILD".equals(token.getTokenType())) {
            throw new IllegalArgumentException("Invalid token type for child link confirmation.");
        }
        if (!token.isUsable()) {
            throw new IllegalArgumentException("Verification token has already been used or expired.");
        }

        Student student = token.getStudent();
        if (student == null) {
            throw new IllegalArgumentException("Student record no longer exists for this link request.");
        }

        student.setParent(token.getParent());
        student.setParentLinkVerified(true);
        student.setPendingParentEmail(null);
        studentRepo.save(student);

        token.setUsedAt(LocalDateTime.now());
        tokenRepo.save(token);

        return Map.of(
                "linked", true,
                "studentName", student.getName(),
                "parentEmail", token.getParent().getEmail(),
                "message", "Child account linked and verified successfully."
        );
    }
}
