package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.LoginRequest;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.jwt.JwtUtil;
import org.gamifiedplatform.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AdminUserRepository adminUserRepo;
    private final StudentRepository studentRepo;
    private final ParentRepository parentRepo;
    private final TeacherRepository teacherRepo;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder encoder;

    public Map<String, String> login(LoginRequest req) {
        String role = req.getRole().trim().toUpperCase();
        String email = req.getEmail().trim().toLowerCase();

        Map<String, String> result = switch (role) {
            case "ADMIN" -> loginAdmin(email, req.getPassword());
            case "STUDENT" -> loginStudent(email, req.getPassword());
            case "TEACHER" -> loginTeacher(email, req.getPassword());
            case "PARENT" -> loginParent(email, req.getPassword());
            default -> throw new IllegalArgumentException("Invalid role: " + role);
        };
        return result;
    }

    private Map<String, String> loginAdmin(String email, String rawPassword) {
        AdminUser admin = adminUserRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));
        if (!Boolean.TRUE.equals(admin.getActive()) || !encoder.matches(rawPassword, admin.getPasswordHash())) {
            throw new RuntimeException("Invalid email or password");
        }
        String token = jwtUtil.generateToken(admin.getEmail(), "ADMIN");
        return Map.of("token", token, "role", "ADMIN", "name", admin.getName(), "email", admin.getEmail());
    }

    private Map<String, String> loginStudent(String email, String rawPassword) {
        Student student = studentRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));
        if (!encoder.matches(rawPassword, student.getPassword())) {
            throw new RuntimeException("Invalid email or password");
        }
        String token = jwtUtil.generateToken(student.getEmail(), "STUDENT");
        return Map.of("token", token, "role", "STUDENT", "name", student.getName() != null ? student.getName() : "", "email", student.getEmail());
    }

    private Map<String, String> loginTeacher(String email, String rawPassword) {
        Teacher teacher = teacherRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));
        if (!encoder.matches(rawPassword, teacher.getPassword())) {
            throw new RuntimeException("Invalid email or password");
        }
        String token = jwtUtil.generateToken(teacher.getEmail(), "TEACHER");
        return Map.of("token", token, "role", "TEACHER", "name", teacher.getName() != null ? teacher.getName() : "", "email", teacher.getEmail());
    }

    private Map<String, String> loginParent(String email, String rawPassword) {
        Parent parent = parentRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));
        if (Boolean.FALSE.equals(parent.getAccountActivated())) {
            throw new RuntimeException("Parent account is not activated yet. Please use the activation link sent to your email.");
        }
        if (!encoder.matches(rawPassword, parent.getPassword())) {
            throw new RuntimeException("Invalid email or password");
        }
        String token = jwtUtil.generateToken(parent.getEmail(), "PARENT");
        return Map.of("token", token, "role", "PARENT", "name", parent.getName() != null ? parent.getName() : "", "email", parent.getEmail());
    }
}
