package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ChangePasswordRequest;
import org.gamifiedplatform.dto.UpdateProfileRequest;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ParentService {

    private final StudentRepository studentRepo;
    private final ProgressRepository progressRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final ParentRepository parentRepo;
    private final PasswordEncoder encoder;

    public Parent getParentByEmail(String email) {
        return parentRepo.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Parent not found"));
    }

    public List<Student> getChildrenByParentEmail(String parentEmail) {
        Parent parent = getParentByEmail(parentEmail);
        return studentRepo.findAllByParent_ParentIdOrderByStudentIdAsc(parent.getParentId()).stream()
                .filter(c -> !Boolean.FALSE.equals(c.getParentLinkVerified()))
                .toList();
    }

    public Student getChildByParentEmail(String parentEmail) {
        return getChildByParentEmail(parentEmail, null);
    }

    public Student getChildByParentEmail(String parentEmail, Long studentId) {
        List<Student> children = getChildrenByParentEmail(parentEmail);
        if (children.isEmpty()) {
            throw new RuntimeException("No verified child linked to this parent account");
        }
        if (studentId == null) {
            return children.get(0);
        }
        return children.stream()
                .filter(c -> studentId.equals(c.getStudentId()))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException("You may only access your own verified linked children"));
    }

    @Transactional
    public Parent updateProfile(String email, UpdateProfileRequest req) {
        Parent parent = getParentByEmail(email);
        if (req.getName() != null && !req.getName().isBlank()) parent.setName(req.getName().trim());
        if (req.getMobile() != null && !req.getMobile().isBlank()) parent.setMobile(req.getMobile().trim());
        return parentRepo.save(parent);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        Parent parent = getParentByEmail(email);
        if (!encoder.matches(req.getCurrentPassword(), parent.getPassword()))
            throw new RuntimeException("Current password is incorrect");
        parent.setPassword(encoder.encode(req.getNewPassword()));
        parentRepo.save(parent);
    }

    public List<Progress> getChildProgress(String parentEmail, Long studentId) {
        Student child = getChildByParentEmail(parentEmail, studentId);
        return progressRepo.findByStudent_StudentId(child.getStudentId());
    }

    public List<StudentBadge> getChildBadges(String parentEmail, Long studentId) {
        Student child = getChildByParentEmail(parentEmail, studentId);
        return studentBadgeRepo.findByStudent_StudentId(child.getStudentId());
    }
}
