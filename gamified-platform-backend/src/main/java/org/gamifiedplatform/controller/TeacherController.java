package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/teacher")
@RequiredArgsConstructor
public class TeacherController {

    private final CourseService courseService;
    private final LessonService lessonService;
    private final QuizService quizService;
    private final StudentService studentService;
    private final TeacherService teacherService;
    private final AnalyticsService analyticsService;

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<TeacherAnalyticsDto>> getAnalytics(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Teacher analytics fetched", analyticsService.getTeacherAnalytics(auth.getName())));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<Teacher>> profile(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Profile fetched", teacherService.getByEmail(auth.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<Teacher>> updateProfile(Authentication auth,
                                                               @RequestBody UpdateProfileRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", teacherService.updateProfile(auth.getName(), req)));
    }

    @PutMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(Authentication auth,
                                                             @Valid @RequestBody ChangePasswordRequest req) {
        teacherService.changePassword(auth.getName(), req);
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    @PostMapping("/course")
    public ResponseEntity<ApiResponse<Course>> createCourse(@Valid @RequestBody CourseRequest req, Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Course created", courseService.create(req, auth.getName())));
    }

    @GetMapping("/courses")
    public ResponseEntity<ApiResponse<List<Course>>> getCourses() {
        return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getAll()));
    }

    @PutMapping("/course/{id}")
    public ResponseEntity<ApiResponse<Course>> updateCourse(@PathVariable Long id, @Valid @RequestBody CourseRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Course updated", courseService.update(id, req)));
    }

    @DeleteMapping("/course/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCourse(@PathVariable Long id) {
        courseService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Course deleted", null));
    }

    @PostMapping("/lesson")
    public ResponseEntity<ApiResponse<Lesson>> createLesson(@Valid @RequestBody LessonRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Lesson created", lessonService.create(req)));
    }

    @PostMapping("/quiz")
    public ResponseEntity<ApiResponse<Quiz>> createQuiz(@Valid @RequestBody QuizRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Quiz created", quizService.create(req)));
    }

    @GetMapping("/students")
    public ResponseEntity<ApiResponse<List<Student>>> viewStudents() {
        return ResponseEntity.ok(ApiResponse.ok("Students fetched", studentService.getAllStudents()));
    }

    @GetMapping("/student/{id}/progress")
    public ResponseEntity<ApiResponse<List<Progress>>> viewProgress(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Progress fetched", studentService.getProgress(id)));
    }
}
