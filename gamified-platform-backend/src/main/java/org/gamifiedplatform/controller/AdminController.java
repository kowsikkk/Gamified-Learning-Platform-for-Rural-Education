package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final TeacherService teacherService;
    private final StudentService studentService;
    private final CourseService courseService;
    private final QuizService quizService;
    private final AdminService adminService;
    private final BadgeRepository badgeRepo;
    private final ParentRepository parentRepo;
    private final LessonRepository lessonRepo;
    private final StudentRepository studentRepo;
    private final AnalyticsService analyticsService;
    private final StudentClusteringService studentClusteringService;

    // ── Analytics ──────────────────────────────────────────────
    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<AdminAnalyticsDto>> getAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok("Admin analytics fetched", analyticsService.getAdminAnalytics()));
    }

    @GetMapping("/analytics/clusters")
    public ResponseEntity<ApiResponse<StudentClusteringReportDto>> getStudentClusters(
            @RequestParam(required = false) Integer k) {
        return ResponseEntity.ok(ApiResponse.ok("Platform student clusters computed", studentClusteringService.clusterForAdmin(k)));
    }

    // ── Dashboard ──────────────────────────────────────────────
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.ok("Stats fetched", adminService.getDashboardStats()));
    }

    // ── Students ───────────────────────────────────────────────
    @GetMapping("/students")
    public ResponseEntity<ApiResponse<List<Student>>> getStudents() {
        return ResponseEntity.ok(ApiResponse.ok("Students fetched", studentService.getAllStudents()));
    }

    @GetMapping("/students/{id}")
    public ResponseEntity<ApiResponse<Student>> getStudent(@PathVariable Long id) {
        Student s = studentRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found: " + id));
        return ResponseEntity.ok(ApiResponse.ok("Student fetched", s));
    }

    @PutMapping("/students/{id}")
    public ResponseEntity<ApiResponse<Student>> updateStudent(@PathVariable Long id,
                                                              @Valid @RequestBody UpdateProfileRequest req) {
        Student s = studentRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found: " + id));
        if (req.getName() != null && !req.getName().isBlank()) s.setName(req.getName().trim());
        if (req.getStudentClass() != null && !req.getStudentClass().isBlank()) s.setStudentClass(req.getStudentClass().trim());
        if (req.getSchool() != null && !req.getSchool().isBlank()) s.setSchool(req.getSchool().trim());
        if (req.getVillage() != null) s.setVillage(req.getVillage().trim());
        return ResponseEntity.ok(ApiResponse.ok("Student updated", studentRepo.save(s)));
    }

    @DeleteMapping("/students/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteStudent(@PathVariable Long id) {
        studentRepo.deleteById(id);
        return ResponseEntity.ok(ApiResponse.ok("Student deleted", null));
    }

    // ── Teachers ───────────────────────────────────────────────
    @PostMapping("/teacher")
    public ResponseEntity<ApiResponse<Teacher>> createTeacher(@Valid @RequestBody TeacherRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Teacher created", teacherService.create(req)));
    }

    @GetMapping("/teachers")
    public ResponseEntity<ApiResponse<List<Teacher>>> getTeachers() {
        return ResponseEntity.ok(ApiResponse.ok("Teachers fetched", teacherService.getAll()));
    }

    @PutMapping("/teacher/{id}")
    public ResponseEntity<ApiResponse<Teacher>> updateTeacher(@PathVariable Long id,
                                                              @Valid @RequestBody TeacherUpdateRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Teacher updated", teacherService.update(id, req)));
    }

    @DeleteMapping("/teacher/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTeacher(@PathVariable Long id) {
        teacherService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Teacher deleted", null));
    }

    // ── Parents ────────────────────────────────────────────────
    @GetMapping("/parents")
    public ResponseEntity<ApiResponse<List<Parent>>> getParents() {
        return ResponseEntity.ok(ApiResponse.ok("Parents fetched", parentRepo.findAll()));
    }

    // ── Courses ────────────────────────────────────────────────
    @GetMapping("/courses")
    public ResponseEntity<ApiResponse<List<Course>>> getCourses() {
        return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getAll()));
    }

    @DeleteMapping("/courses/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCourse(@PathVariable Long id) {
        courseService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Course deleted", null));
    }

    // ── Lessons ────────────────────────────────────────────────
    @GetMapping("/lessons")
    public ResponseEntity<ApiResponse<List<Lesson>>> getLessons() {
        return ResponseEntity.ok(ApiResponse.ok("Lessons fetched", lessonRepo.findAll()));
    }

    @DeleteMapping("/lessons/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteLesson(@PathVariable Long id) {
        lessonRepo.deleteById(id);
        return ResponseEntity.ok(ApiResponse.ok("Lesson deleted", null));
    }

    // ── Quizzes ────────────────────────────────────────────────
    @GetMapping("/quizzes")
    public ResponseEntity<ApiResponse<List<Quiz>>> getQuizzes() {
        return ResponseEntity.ok(ApiResponse.ok("Quizzes fetched", quizService.getAll()));
    }

    @DeleteMapping("/quizzes/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteQuiz(@PathVariable Long id) {
        quizService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Quiz deleted", null));
    }

    // ── Badges ─────────────────────────────────────────────────
    @GetMapping("/badges")
    public ResponseEntity<ApiResponse<List<Badge>>> getBadges() {
        return ResponseEntity.ok(ApiResponse.ok("Badges fetched", badgeRepo.findAll()));
    }

    @PostMapping("/badges")
    public ResponseEntity<ApiResponse<Badge>> createBadge(@RequestBody Badge badge) {
        return ResponseEntity.ok(ApiResponse.ok("Badge created", badgeRepo.save(badge)));
    }

    @PutMapping("/badges/{id}")
    public ResponseEntity<ApiResponse<Badge>> updateBadge(@PathVariable Long id,
                                                          @RequestBody Badge req) {
        Badge badge = badgeRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Badge not found: " + id));
        if (req.getBadgeName() != null && !req.getBadgeName().isBlank()) {
            badge.setBadgeName(req.getBadgeName().trim());
        }
        if (req.getDescription() != null) {
            badge.setDescription(req.getDescription());
        }
        if (req.getImage() != null && !req.getImage().isBlank()) {
            badge.setImage(req.getImage().trim());
        }
        return ResponseEntity.ok(ApiResponse.ok("Badge updated", badgeRepo.save(badge)));
    }

    @DeleteMapping("/badges/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBadge(@PathVariable Long id) {
        badgeRepo.deleteById(id);
        return ResponseEntity.ok(ApiResponse.ok("Badge deleted", null));
    }

    // ── Reports ────────────────────────────────────────────────
    @GetMapping("/reports/villages")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getVillageReport() {
        return ResponseEntity.ok(ApiResponse.ok("Village report", adminService.getVillageReport()));
    }

    @GetMapping("/reports/courses")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getCourseReport() {
        return ResponseEntity.ok(ApiResponse.ok("Course report", adminService.getCourseReport()));
    }
}
