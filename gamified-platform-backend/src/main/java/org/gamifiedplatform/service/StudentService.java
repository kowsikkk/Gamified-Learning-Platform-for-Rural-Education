package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.mail.MailService;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.util.TokenUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentService {

    private final StudentRepository studentRepo;
    private final ParentRepository parentRepo;
    private final ProgressRepository progressRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final PasswordEncoder encoder;
    private final MailService mailService;
    private final ParentAccountService parentAccountService;
    private final StreakService streakService;
    private final QuizAttemptScoringService scoringService;

    @Transactional
    public Student register(StudentRegisterRequest req) {
        String studentEmail = req.getEmail().trim().toLowerCase();
        String parentEmail = req.getParentEmail().trim().toLowerCase();

        if (studentRepo.existsByEmail(studentEmail)) {
            throw new IllegalArgumentException("Email already registered: " + studentEmail);
        }

        Optional<Parent> existingParentOpt = parentRepo.findByEmail(parentEmail);

        if (existingParentOpt.isPresent()) {
            // Do NOT auto-link silently to an existing parent account; require verification token approval.
            Parent existingParent = existingParentOpt.get();
            Student student = Student.builder()
                    .name(req.getName().trim())
                    .email(studentEmail)
                    .password(encoder.encode(req.getPassword()))
                    .school(req.getSchool())
                    .studentClass(req.getStudentClass())
                    .village(req.getVillage())
                    .pendingParentEmail(parentEmail)
                    .parentLinkVerified(false)
                    .role(Role.STUDENT)
                    .build();
            Student saved = studentRepo.save(student);

            String rawToken = parentAccountService.createActivationToken(existingParent, saved, "LINK_CHILD");
            try {
                mailService.sendParentChildLinkVerification(parentEmail, existingParent.getName(), saved.getName(), rawToken);
            } catch (Exception e) {
                log.warn("Parent child-link verification email failed for {}: {}", parentEmail, e.getMessage());
            }
            return saved;
        }

        // New parent account: create inactive with an unusable random BCrypt password and send one-time activation link.
        String unusablePassword = TokenUtil.generateSecureToken();
        Parent parent = Parent.builder()
                .name(req.getParentName().trim())
                .email(parentEmail)
                .mobile(req.getParentMobile())
                .relationship(req.getParentRelationship())
                .password(encoder.encode(unusablePassword))
                .accountActivated(false)
                .emailVerified(false)
                .role(Role.PARENT)
                .build();
        Parent savedParent = parentRepo.save(parent);

        Student student = Student.builder()
                .name(req.getName().trim())
                .email(studentEmail)
                .password(encoder.encode(req.getPassword()))
                .school(req.getSchool())
                .studentClass(req.getStudentClass())
                .village(req.getVillage())
                .parent(savedParent)
                .pendingParentEmail(parentEmail)
                .parentLinkVerified(false)
                .role(Role.STUDENT)
                .build();
        Student saved = studentRepo.save(student);

        String rawToken = parentAccountService.createActivationToken(savedParent, saved, "ACTIVATION");
        try {
            mailService.sendParentActivationLink(parentEmail, savedParent.getName(), saved.getName(), rawToken);
        } catch (Exception e) {
            log.warn("Parent activation email failed for {}: {}", parentEmail, e.getMessage());
        }
        return saved;
    }

    public Student getProfile(String email) {
        Student s = studentRepo.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Student not found"));
        try {
            streakService.checkAndUpdateStreak(s);
        } catch (Exception e) {
            log.warn("Streak update skipped for {}: {}", email, e.getMessage());
        }
        return s;
    }

    @Transactional
    public Student updateProfile(String email, UpdateProfileRequest req) {
        Student student = getProfile(email);
        if (req.getName() != null && !req.getName().isBlank()) student.setName(req.getName().trim());
        if (req.getSchool() != null && !req.getSchool().isBlank()) student.setSchool(req.getSchool().trim());
        if (req.getStudentClass() != null && !req.getStudentClass().isBlank()) student.setStudentClass(req.getStudentClass().trim());
        if (req.getVillage() != null) student.setVillage(req.getVillage().trim());
        return studentRepo.save(student);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        Student student = getProfile(email);
        if (!encoder.matches(req.getCurrentPassword(), student.getPassword()))
            throw new RuntimeException("Current password is incorrect");
        student.setPassword(encoder.encode(req.getNewPassword()));
        studentRepo.save(student);
    }

    @Transactional
    public QuizSubmitResponseDto submitQuiz(String email, QuizSubmitRequest req) {
        Student student = getProfile(email);
        return scoringService.processAttempt(
                student,
                req.getAttemptId(),
                req.getLessonId(),
                req.getContentVersion(),
                req.getAnswers(),
                req.getTimeSpentSeconds(),
                "ONLINE",
                true
        );
    }

    public List<Student> getAllStudents() { return studentRepo.findAll(); }
    public List<Progress> getProgress(Long studentId) { return progressRepo.findByStudent_StudentId(studentId); }
    public List<StudentBadge> getBadges(Long studentId) { return studentBadgeRepo.findByStudent_StudentId(studentId); }
}
