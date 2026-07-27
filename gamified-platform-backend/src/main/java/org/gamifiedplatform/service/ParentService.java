package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ChangePasswordRequest;
import org.gamifiedplatform.dto.UpdateProfileRequest;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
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
        return parentRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Parent not found"));
    }

    public Student getChildByParentEmail(String parentEmail) {
        Parent parent = getParentByEmail(parentEmail);
        return studentRepo.findAll().stream()
                .filter(s -> s.getParent() != null && s.getParent().getParentId().equals(parent.getParentId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No child linked to this parent"));
    }

    @Transactional
    public Parent updateProfile(String email, UpdateProfileRequest req) {
        Parent parent = getParentByEmail(email);
        if (req.getName() != null && !req.getName().isBlank()) parent.setName(req.getName());
        if (req.getMobile() != null && !req.getMobile().isBlank()) parent.setMobile(req.getMobile());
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

    public List<Progress> getChildProgress(String parentEmail) {
        Student child = getChildByParentEmail(parentEmail);
        return progressRepo.findByStudent_StudentId(child.getStudentId());
    }

    public List<StudentBadge> getChildBadges(String parentEmail) {
        Student child = getChildByParentEmail(parentEmail);
        return studentBadgeRepo.findByStudent_StudentId(child.getStudentId());
    }
}
