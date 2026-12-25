package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ChangePasswordRequest;
import org.gamifiedplatform.dto.TeacherRequest;
import org.gamifiedplatform.dto.TeacherUpdateRequest;
import org.gamifiedplatform.dto.UpdateProfileRequest;
import org.gamifiedplatform.entity.Role;
import org.gamifiedplatform.entity.Teacher;
import org.gamifiedplatform.repository.TeacherRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TeacherService {

    private final TeacherRepository teacherRepo;
    private final PasswordEncoder encoder;

    public Teacher create(TeacherRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        if (teacherRepo.existsByEmail(email))
            throw new RuntimeException("Email already exists: " + email);
        Teacher teacher = Teacher.builder()
                .name(req.getName().trim())
                .email(email)
                .password(encoder.encode(req.getPassword()))
                .subject(req.getSubject())
                .role(Role.TEACHER)
                .build();
        return teacherRepo.save(teacher);
    }

    public Teacher getByEmail(String email) {
        return teacherRepo.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Teacher not found"));
    }

    public List<Teacher> getAll() { return teacherRepo.findAll(); }

    public Teacher getById(Long id) {
        return teacherRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Teacher not found: " + id));
    }

    @Transactional
    public Teacher updateProfile(String email, UpdateProfileRequest req) {
        Teacher teacher = getByEmail(email);
        if (req.getName() != null && !req.getName().isBlank()) teacher.setName(req.getName().trim());
        if (req.getSubject() != null && !req.getSubject().isBlank()) teacher.setSubject(req.getSubject().trim());
        return teacherRepo.save(teacher);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        Teacher teacher = getByEmail(email);
        if (!encoder.matches(req.getCurrentPassword(), teacher.getPassword()))
            throw new RuntimeException("Current password is incorrect");
        teacher.setPassword(encoder.encode(req.getNewPassword()));
        teacherRepo.save(teacher);
    }

    public Teacher update(Long id, TeacherRequest req) {
        Teacher teacher = getById(id);
        teacher.setName(req.getName().trim());
        teacher.setSubject(req.getSubject());
        if (req.getPassword() != null && !req.getPassword().isBlank())
            teacher.setPassword(encoder.encode(req.getPassword()));
        return teacherRepo.save(teacher);
    }

    public Teacher update(Long id, TeacherUpdateRequest req) {
        Teacher teacher = getById(id);
        teacher.setName(req.getName().trim());
        teacher.setSubject(req.getSubject());
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            teacher.setPassword(encoder.encode(req.getPassword()));
        }
        return teacherRepo.save(teacher);
    }

    public void delete(Long id) { teacherRepo.deleteById(id); }
}
