package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.service.AdaptiveLearningService;
import org.gamifiedplatform.service.ParentService;
import org.gamifiedplatform.service.AnalyticsService;
import org.gamifiedplatform.dto.ChangePasswordRequest;
import org.gamifiedplatform.dto.ParentAnalyticsDto;
import org.gamifiedplatform.dto.UpdateProfileRequest;
import org.gamifiedplatform.entity.Parent;
import org.gamifiedplatform.entity.Progress;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentBadge;
import org.gamifiedplatform.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/parent")
@RequiredArgsConstructor
public class ParentController {

    private final ParentService parentService;
    private final AnalyticsService analyticsService;
    private final AdaptiveLearningService adaptiveLearningService;

    @GetMapping("/child/mastery")
    public ResponseEntity<ApiResponse<List<org.gamifiedplatform.dto.AdaptiveRecommendationDto>>> getChildMastery(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        Student child = parentService.getChildByParentEmail(auth.getName(), studentId);
        return ResponseEntity.ok(ApiResponse.ok("Child mastery summary fetched", adaptiveLearningService.getOverviewForStudent(child)));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<ParentAnalyticsDto>> getAnalytics(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        return ResponseEntity.ok(ApiResponse.ok("Parent analytics fetched", analyticsService.getParentAnalytics(auth.getName(), studentId)));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<Parent>> profile(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Profile fetched", parentService.getParentByEmail(auth.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<Parent>> updateProfile(Authentication auth,
                                                             @RequestBody UpdateProfileRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", parentService.updateProfile(auth.getName(), req)));
    }

    @PutMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(Authentication auth,
                                                            @Valid @RequestBody ChangePasswordRequest req) {
        parentService.changePassword(auth.getName(), req);
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    @GetMapping("/children")
    public ResponseEntity<ApiResponse<List<Student>>> getChildren(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Children fetched", parentService.getChildrenByParentEmail(auth.getName())));
    }

    @GetMapping("/child")
    public ResponseEntity<ApiResponse<Student>> getChild(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        return ResponseEntity.ok(ApiResponse.ok("Child fetched", parentService.getChildByParentEmail(auth.getName(), studentId)));
    }

    @GetMapping("/child/progress")
    public ResponseEntity<ApiResponse<List<Progress>>> getProgress(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        return ResponseEntity.ok(ApiResponse.ok("Progress fetched", parentService.getChildProgress(auth.getName(), studentId)));
    }

    @GetMapping("/child/xp")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> getXp(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        Student child = parentService.getChildByParentEmail(auth.getName(), studentId);
        return ResponseEntity.ok(ApiResponse.ok("XP fetched",
                Map.of("xp", child.getXp(), "level", child.getLevel(), "coins", child.getCoins())));
    }

    @GetMapping("/child/badges")
    public ResponseEntity<ApiResponse<List<StudentBadge>>> getBadges(
            Authentication auth,
            @RequestParam(required = false) Long studentId) {
        return ResponseEntity.ok(ApiResponse.ok("Badges fetched", parentService.getChildBadges(auth.getName(), studentId)));
    }
}
