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

    private final StudentRepository studentRepo;
    private final ParentRepository parentRepo;
    private final TeacherRepository teacherRepo;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder encoder;

    private static final String ADMIN_EMAIL = "admin@gmail.com";
    private static final String ADMIN_PASSWORD = "kk";

    public Map<String, String> login(LoginRequest req) {
        String role = req.getRole().toUpperCase();
        String token = switch (role) {
            case "ADMIN" -> loginAdmin(req);
            case "STUDENT" -> loginStudent(req);
            case "TEACHER" -> loginTeacher(req);
            case "PARENT" -> loginParent(req);
            default -> throw new RuntimeException("Invalid role: " + role);
        };
        return Map.of("token", token, "role", role);
    }

    private String loginAdmin(LoginRequest req) {
        if (!ADMIN_EMAIL.equals(req.getEmail()) || !ADMIN_PASSWORD.equals(req.getPassword())) {
            throw new RuntimeException("Invalid admin credentials");
        }
        return jwtUtil.generateToken(req.getEmail(), "ADMIN");
    }

    private String loginStudent(LoginRequest req) {
        Student student = studentRepo.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("Student not found"));
        if (!encoder.matches(req.getPassword(), student.getPassword())) {
            throw new RuntimeException("Invalid password");
        }
        return jwtUtil.generateToken(student.getEmail(), "STUDENT");
    }

    private String loginTeacher(LoginRequest req) {
        Teacher teacher = teacherRepo.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("Teacher not found"));
        if (!encoder.matches(req.getPassword(), teacher.getPassword())) {
            throw new RuntimeException("Invalid password");
        }
        return jwtUtil.generateToken(teacher.getEmail(), "TEACHER");
    }

    private String loginParent(LoginRequest req) {
        Parent parent = parentRepo.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("Parent not found"));
        if (!encoder.matches(req.getPassword(), parent.getPassword())) {
            throw new RuntimeException("Invalid password");
        }
        return jwtUtil.generateToken(parent.getEmail(), "PARENT");
    }
}
