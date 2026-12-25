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
    private final StudentAccessService studentAccessService;
    private final AdaptiveLearningService adaptiveLearningService;
    private final StudentClusteringService studentClusteringService;

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<TeacherAnalyticsDto>> getAnalytics(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Teacher analytics fetched", analyticsService.getTeacherAnalytics(auth.getName())));
    }

    @GetMapping("/analytics/clusters")
    public ResponseEntity<ApiResponse<StudentClusteringReportDto>> getStudentClusters(
            Authentication auth,
            @RequestParam(required = false) Integer k) {
        if (studentAccessService.hasRole(auth, "ROLE_ADMIN")) {
            return ResponseEntity.ok(ApiResponse.ok("Student clusters computed", studentClusteringService.clusterForAdmin(k)));
        }
        return ResponseEntity.ok(ApiResponse.ok("Student clusters computed", studentClusteringService.clusterForTeacher(auth.getName(), k)));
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
    public ResponseEntity<ApiResponse<List<Course>>> getCourses(Authentication auth) {
        if (studentAccessService.hasRole(auth, "ROLE_ADMIN")) {
            return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getAll()));
        }
        return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getByTeacherEmail(auth.getName())));
    }

    @PutMapping("/course/{id}")
    public ResponseEntity<ApiResponse<Course>> updateCourse(@PathVariable Long id,
                                                            @Valid @RequestBody CourseRequest req,
                                                            Authentication auth) {
        Course course = courseService.getById(id);
        courseService.assertCanManageCourse(auth, course);
        return ResponseEntity.ok(ApiResponse.ok("Course updated", courseService.update(id, req)));
    }

    @DeleteMapping("/course/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCourse(@PathVariable Long id, Authentication auth) {
        Course course = courseService.getById(id);
        courseService.assertCanManageCourse(auth, course);
        courseService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Course deleted", null));
    }

    @PostMapping("/lesson")
    public ResponseEntity<ApiResponse<Lesson>> createLesson(@Valid @RequestBody LessonRequest req, Authentication auth) {
        Course course = courseService.getById(req.getCourseId());
        courseService.assertCanManageCourse(auth, course);
        return ResponseEntity.ok(ApiResponse.ok("Lesson created", lessonService.create(req)));
    }

    @PostMapping("/quiz")
    public ResponseEntity<ApiResponse<Quiz>> createQuiz(@Valid @RequestBody QuizRequest req, Authentication auth) {
        Lesson lesson = lessonService.getById(req.getLessonId());
        if (lesson.getCourse() != null) {
            courseService.assertCanManageCourse(auth, lesson.getCourse());
        }
        return ResponseEntity.ok(ApiResponse.ok("Quiz created", quizService.create(req)));
    }

    @GetMapping("/students")
    public ResponseEntity<ApiResponse<List<Student>>> viewStudents(Authentication auth) {
        if (studentAccessService.hasRole(auth, "ROLE_ADMIN")) {
            return ResponseEntity.ok(ApiResponse.ok("Students fetched", studentService.getAllStudents()));
        }
        return ResponseEntity.ok(ApiResponse.ok("Students fetched", studentAccessService.getAuthorizedStudentsForTeacher(auth.getName())));
    }

    @GetMapping("/student/{id}/progress")
    public ResponseEntity<ApiResponse<List<Progress>>> viewProgress(@PathVariable Long id, Authentication auth) {
        studentAccessService.assertCanAccessStudent(auth, id);
        return ResponseEntity.ok(ApiResponse.ok("Progress fetched", studentService.getProgress(id)));
    }

    @GetMapping("/student/{id}/adaptive")
    public ResponseEntity<ApiResponse<List<AdaptiveRecommendationDto>>> viewStudentAdaptive(@PathVariable Long id, Authentication auth) {
        studentAccessService.assertCanAccessStudent(auth, id);
        Student student = studentService.getAllStudents().stream()
                .filter(s -> id.equals(s.getStudentId())).findFirst()
                .orElseThrow(() -> new RuntimeException("Student not found: " + id));
        return ResponseEntity.ok(ApiResponse.ok("Adaptive recommendations fetched", adaptiveLearningService.getOverviewForStudent(student)));
    }
}
