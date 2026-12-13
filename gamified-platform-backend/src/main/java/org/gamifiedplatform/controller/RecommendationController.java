package org.gamifiedplatform.controller;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.LearningRecommendation;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.RecommendationService;
import org.gamifiedplatform.service.StudentAccessService;
import org.gamifiedplatform.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recommendation")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final StudentService studentService;
    private final StudentAccessService studentAccessService;

    // Feature 2: Personalized Learning Recommendations for Logged-in Student
    @GetMapping("/student")
    public ResponseEntity<ApiResponse<List<LearningRecommendation>>> getRecommendations(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        Student student = studentService.getProfile(auth.getName());
        List<LearningRecommendation> recommendations = recommendationService.getRecommendationsForStudent(student);
        return ResponseEntity.ok(ApiResponse.ok("Personalized recommendations fetched", recommendations));
    }

    // Feature 2: Recommendations by Student ID (For Parents, Teachers, Admins, or own Student)
    @GetMapping("/student/{studentId}")
    public ResponseEntity<ApiResponse<List<LearningRecommendation>>> getRecommendationsByStudentId(
            Authentication auth,
            @PathVariable Long studentId) {
        studentAccessService.assertCanAccessStudent(auth, studentId);
        List<LearningRecommendation> recommendations = recommendationService.getRecommendationsByStudentId(studentId);
        return ResponseEntity.ok(ApiResponse.ok("Student recommendations fetched", recommendations));
    }
}
