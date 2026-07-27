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
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;
    private final CourseService courseService;
    private final LessonService lessonService;
    private final QuizService quizService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Student>> register(@Valid @RequestBody StudentRegisterRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Student registered successfully", studentService.register(req)));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<Student>> profile(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Profile fetched", studentService.getProfile(auth.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<Student>> updateProfile(Authentication auth,
                                                               @RequestBody UpdateProfileRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", studentService.updateProfile(auth.getName(), req)));
    }

    @PutMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(Authentication auth,
                                                             @Valid @RequestBody ChangePasswordRequest req) {
        studentService.changePassword(auth.getName(), req);
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    @GetMapping("/courses")
    public ResponseEntity<ApiResponse<List<Course>>> courses(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        Integer grade = null;
        try {
            if (student.getStudentClass() != null)
                grade = Integer.parseInt(student.getStudentClass().replaceAll("\\D", ""));
        } catch (NumberFormatException ignored) {}
        List<Course> courses = (grade != null) ? courseService.getByGrade(grade) : courseService.getAll();
        return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courses));
    }

    @GetMapping("/lessons/{courseId}")
    public ResponseEntity<ApiResponse<List<Lesson>>> lessons(@PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.ok("Lessons fetched", lessonService.getByCourse(courseId)));
    }

    @GetMapping("/quiz/{lessonId}")
    public ResponseEntity<ApiResponse<List<Quiz>>> quiz(@PathVariable Long lessonId) {
        return ResponseEntity.ok(ApiResponse.ok("Quiz fetched", quizService.getByLesson(lessonId)));
    }

    @GetMapping("/progress")
    public ResponseEntity<ApiResponse<List<Progress>>> progress(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Progress fetched", studentService.getProgress(student.getStudentId())));
    }

    @PostMapping("/quiz/submit")
    public ResponseEntity<ApiResponse<Student>> submitQuiz(Authentication auth,
                                                            @RequestBody QuizSubmitRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Quiz submitted", studentService.submitQuiz(auth.getName(), req)));
    }

    @GetMapping("/badges")
    public ResponseEntity<ApiResponse<List<StudentBadge>>> badges(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Badges fetched", studentService.getBadges(student.getStudentId())));
    }
}
