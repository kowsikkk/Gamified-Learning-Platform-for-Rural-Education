package org.gamifiedplatform.controller;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.LeaderboardEntryDto;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class LeaderboardController {

    private final StudentService studentService;

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<LeaderboardEntryDto>>> getLeaderboard() {
        List<Student> sorted = studentService.getAllStudents().stream()
                .sorted(Comparator.comparingInt((Student s) -> s.getXp() != null ? s.getXp() : 0).reversed())
                .toList();

        List<LeaderboardEntryDto> entries = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Student s = sorted.get(i);
            entries.add(LeaderboardEntryDto.builder()
                    .rank(i + 1)
                    .displayName(toSafeDisplayName(s.getName()))
                    .xp(s.getXp() != null ? s.getXp() : 0)
                    .level(s.getLevel() != null ? s.getLevel() : 1)
                    .avatar(s.getAvatar() != null ? s.getAvatar() : "boy")
                    .profileFrame(s.getProfileFrame() != null ? s.getProfileFrame() : "none")
                    .build());
        }
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard fetched", entries));
    }

    private String toSafeDisplayName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "Scholar";
        }
        String[] parts = rawName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        return parts[0] + " " + Character.toUpperCase(parts[parts.length - 1].charAt(0)) + ".";
    }
}
