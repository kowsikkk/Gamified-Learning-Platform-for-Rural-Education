package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;
    private final CourseService courseService;
    private final LessonService lessonService;
    private final QuizService quizService;
    private final OfflineSyncService offlineSyncService;
    private final StreakService streakService;
    private final MissionService missionService;
    private final WeeklyChallengeService weeklyChallengeService;
    private final AchievementService achievementService;
    private final ShopService shopService;
    private final CertificateService certificateService;
    private final GameHistoryService gameHistoryService;
    private final QuizAttemptScoringService scoringService;
    private final AdaptiveLearningService adaptiveLearningService;
    private final AnalyticsService analyticsService;
    private final StudentAccessService studentAccessService;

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
        // Teachers/Admins can list courses for authoring without requiring a student profile.
        if (studentAccessService.hasRole(auth, "ROLE_ADMIN")) {
            return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getAll()));
        }
        if (studentAccessService.hasRole(auth, "ROLE_TEACHER")) {
            return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courseService.getByTeacherEmail(auth.getName())));
        }

        Student student = studentService.getProfile(auth.getName());
        Integer grade = StudentAccessService.extractGrade(student.getStudentClass());
        List<Course> courses = (grade != null) ? courseService.getByGrade(grade) : courseService.getAll();
        return ResponseEntity.ok(ApiResponse.ok("Courses fetched", courses));
    }

    @GetMapping("/lessons/{courseId}")
    public ResponseEntity<ApiResponse<List<Lesson>>> lessons(@PathVariable Long courseId, Authentication auth) {
        Course course = courseService.getById(courseId);
        if (studentAccessService.hasRole(auth, "ROLE_TEACHER") && !studentAccessService.hasRole(auth, "ROLE_ADMIN")) {
            courseService.assertCanManageCourse(auth, course);
        }
        return ResponseEntity.ok(ApiResponse.ok("Lessons fetched", lessonService.getByCourse(courseId)));
    }

    /**
     * Online quiz endpoint returns QuizQuestionDto WITHOUT correctAnswer so students cannot read answers before submitting.
     */
    @GetMapping("/quiz/{lessonId}")
    public ResponseEntity<ApiResponse<List<QuizQuestionDto>>> quiz(@PathVariable Long lessonId) {
        Lesson lesson = lessonService.getById(lessonId);
        List<Quiz> quizzes = quizService.getByLesson(lessonId);
        return ResponseEntity.ok(ApiResponse.ok("Quiz fetched", scoringService.toSafeQuestionDtos(lesson, quizzes)));
    }

    @GetMapping("/progress")
    public ResponseEntity<ApiResponse<List<Progress>>> progress(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Progress fetched", studentService.getProgress(student.getStudentId())));
    }

    @PostMapping("/quiz/submit")
    public ResponseEntity<ApiResponse<QuizSubmitResponseDto>> submitQuiz(Authentication auth,
                                                                         @RequestBody QuizSubmitRequest req) {
        QuizSubmitResponseDto result = studentService.submitQuiz(auth.getName(), req);
        return ResponseEntity.ok(ApiResponse.ok(result.getMessage(), result));
    }

    @GetMapping("/badges")
    public ResponseEntity<ApiResponse<List<StudentBadge>>> badges(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Badges fetched", studentService.getBadges(student.getStudentId())));
    }

    // ── Student Analytics & Adaptive Learning ──

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStudentAnalytics(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Student analytics fetched", analyticsService.getStudentAnalytics(student)));
    }

    @GetMapping("/adaptive/overview")
    public ResponseEntity<ApiResponse<List<AdaptiveRecommendationDto>>> getAdaptiveOverview(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Adaptive learning overview fetched", adaptiveLearningService.getOverviewForStudent(student)));
    }

    @GetMapping("/adaptive/{lessonId}")
    public ResponseEntity<ApiResponse<AdaptiveRecommendationDto>> getAdaptiveForLesson(Authentication auth,
                                                                                       @PathVariable Long lessonId) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Adaptive difficulty recommendation fetched", adaptiveLearningService.evaluateForLesson(student, lessonId)));
    }

    // ── Offline Learning & Sync Engine ──

    @GetMapping("/downloadLesson/{lessonId}")
    public ResponseEntity<ApiResponse<OfflineLessonBundleDto>> downloadLesson(@PathVariable Long lessonId) {
        return ResponseEntity.ok(ApiResponse.ok("Offline lesson bundle downloaded", offlineSyncService.downloadLessonBundle(lessonId)));
    }

    @PostMapping("/syncProgress")
    public ResponseEntity<ApiResponse<SyncResponseDto>> syncProgress(Authentication auth,
                                                                     @RequestBody SyncProgressRequest req) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Offline progress synchronized", offlineSyncService.syncProgress(student, req)));
    }

    @PostMapping("/syncRewards")
    public ResponseEntity<ApiResponse<Student>> syncRewards(Authentication auth,
                                                            @RequestBody SyncRewardsRequest req) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Offline rewards synchronized", offlineSyncService.syncRewards(student, req)));
    }

    // ── Achievements, Streak, Missions, Weekly Challenges ──

    @GetMapping("/achievements")
    public ResponseEntity<ApiResponse<List<StudentAchievement>>> getAchievements(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Achievements fetched", achievementService.getStudentAchievements(student)));
    }

    @GetMapping("/streak")
    public ResponseEntity<ApiResponse<DailyStreak>> getStreak(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Daily streak fetched", streakService.getStreak(student.getStudentId())));
    }

    @PostMapping("/streak/claim")
    public ResponseEntity<ApiResponse<ClaimRewardResponseDto>> claimStreak(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Streak claim result", streakService.claimStreakBonus(student)));
    }

    @GetMapping("/missions/daily")
    public ResponseEntity<ApiResponse<List<StudentDailyMission>>> getDailyMissions(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Daily missions fetched", missionService.getOrGenerateDailyMissions(student)));
    }

    @PostMapping("/missions/{missionId}/claim")
    public ResponseEntity<ApiResponse<ClaimRewardResponseDto>> claimMission(Authentication auth,
                                                                            @PathVariable Long missionId) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Mission claim result", missionService.claimMission(student, missionId)));
    }

    @GetMapping("/challenges/weekly")
    public ResponseEntity<ApiResponse<List<StudentWeeklyChallenge>>> getWeeklyChallenges(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Weekly challenges fetched", weeklyChallengeService.getOrGenerateWeeklyChallenges(student)));
    }

    @PostMapping("/challenges/{challengeId}/claim")
    public ResponseEntity<ApiResponse<ClaimRewardResponseDto>> claimChallenge(Authentication auth,
                                                                              @PathVariable Long challengeId) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Challenge claim result", weeklyChallengeService.claimChallenge(student, challengeId)));
    }

    // ── Reward Shop ──

    @GetMapping("/shop/items")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getShopItems(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Shop catalog fetched", shopService.getShopCatalogForStudent(student)));
    }

    @PostMapping("/shop/buy/{itemId}")
    public ResponseEntity<ApiResponse<Student>> buyShopItem(Authentication auth,
                                                            @PathVariable Long itemId) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Item unlocked successfully", shopService.purchaseItem(student, itemId)));
    }

    @PostMapping("/shop/equip")
    public ResponseEntity<ApiResponse<Student>> equipShopItem(Authentication auth,
                                                              @RequestBody EquipItemRequest req) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Item equipped successfully", shopService.equipItem(student, req)));
    }

    // ── Certificates ──

    @GetMapping("/certificate/{courseId}")
    public ResponseEntity<ApiResponse<Certificate>> getCertificate(Authentication auth,
                                                                   @PathVariable Long courseId) {
        Student student = studentService.getProfile(auth.getName());
        Certificate cert = certificateService.generateCertificateIfEligible(student, courseId);
        return ResponseEntity.ok(ApiResponse.ok("Certificate retrieved", cert));
    }

    @GetMapping("/certificate/download/{courseId}")
    public ResponseEntity<byte[]> downloadCertificatePdf(Authentication auth,
                                                         @PathVariable Long courseId) {
        Student student = studentService.getProfile(auth.getName());
        Certificate cert = certificateService.generateCertificateIfEligible(student, courseId);
        try {
            byte[] pdfBytes = certificateService.generateCertificatePdf(cert);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Certificate-" + cert.getCertificateNumber() + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate certificate PDF");
        }
    }

    @GetMapping("/certificates")
    public ResponseEntity<ApiResponse<List<Certificate>>> getAllCertificates(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Certificates fetched", certificateService.getStudentCertificates(student.getStudentId())));
    }

    // ── Game History & Learning Timeline ──

    @GetMapping("/game-history")
    public ResponseEntity<ApiResponse<List<GameHistory>>> getGameHistory(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Game history fetched", gameHistoryService.getStudentGameHistory(student.getStudentId())));
    }

    @GetMapping("/game-stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getGameStats(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Game statistics fetched", gameHistoryService.getGameStats(student.getStudentId())));
    }

    @GetMapping("/learning-history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getLearningHistory(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Learning timeline fetched", gameHistoryService.getLearningHistoryTimeline(student.getStudentId())));
    }
}
