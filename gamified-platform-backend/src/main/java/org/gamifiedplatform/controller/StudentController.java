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

    // ==========================================
    // FEATURE 1 & 16: OFFLINE LEARNING & SYNC ENGINE
    // ==========================================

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

    // ==========================================
    // FEATURE 2: ACHIEVEMENT SYSTEM
    // ==========================================

    @GetMapping("/achievements")
    public ResponseEntity<ApiResponse<List<StudentAchievement>>> getAchievements(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Achievements fetched", achievementService.getStudentAchievements(student)));
    }

    // ==========================================
    // FEATURE 3: DAILY STREAK
    // ==========================================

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

    // ==========================================
    // FEATURE 4: DAILY MISSIONS
    // ==========================================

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

    // ==========================================
    // FEATURE 5: WEEKLY CHALLENGES
    // ==========================================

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

    // ==========================================
    // FEATURE 6 & 7: REWARD SHOP & AVATAR SYSTEM
    // ==========================================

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

    // ==========================================
    // FEATURE 8: CERTIFICATE GENERATION
    // ==========================================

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
        try {
            Student student = studentService.getProfile(auth.getName());
            Certificate cert = certificateService.generateCertificateIfEligible(student, courseId);
            byte[] pdfBytes = certificateService.generateCertificatePdf(cert);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Certificate-" + cert.getCertificateNumber() + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/certificates")
    public ResponseEntity<ApiResponse<List<Certificate>>> getAllCertificates(Authentication auth) {
        Student student = studentService.getProfile(auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("Certificates fetched", certificateService.getStudentCertificates(student.getStudentId())));
    }

    // ==========================================
    // FEATURE 17 & 18: GAME HISTORY & LEARNING HISTORY
    // ==========================================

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
