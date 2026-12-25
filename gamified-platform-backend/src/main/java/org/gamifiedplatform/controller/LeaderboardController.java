package org.gamifiedplatform.controller;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.LeaderboardEntryDto;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.StudentRepository;
import org.gamifiedplatform.response.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

/**
 * Privacy-safe leaderboard with database-level sorting, deterministic tie-breaking
 * (xp DESC, level DESC, studentId ASC), accurate standard competition ranking (1, 1, 3),
 * and pagination support.
 */
@RestController
@RequiredArgsConstructor
public class LeaderboardController {

    private final StudentRepository studentRepo;

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<LeaderboardEntryDto>>> getLeaderboard(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Page<Student> studentPage = fetchSortedPage(page, size);
        List<LeaderboardEntryDto> entries = toRankedEntries(studentPage);
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard fetched", entries));
    }

    @GetMapping("/leaderboard/paged")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLeaderboardPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Student> studentPage = fetchSortedPage(page, size);
        List<LeaderboardEntryDto> entries = toRankedEntries(studentPage);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", entries);
        body.put("page", studentPage.getNumber());
        body.put("size", studentPage.getSize());
        body.put("totalElements", studentPage.getTotalElements());
        body.put("totalPages", studentPage.getTotalPages());
        body.put("hasNext", studentPage.hasNext());
        body.put("hasPrevious", studentPage.hasPrevious());
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard page fetched", body));
    }

    private Page<Student> fetchSortedPage(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        return studentRepo.findAllByOrderByXpDescLevelDescStudentIdAsc(pageable);
    }

    private List<LeaderboardEntryDto> toRankedEntries(Page<Student> studentPage) {
        List<Student> rows = studentPage.getContent();
        List<LeaderboardEntryDto> entries = new ArrayList<>(rows.size());
        Map<Integer, Integer> rankByXpCache = new HashMap<>();

        for (Student s : rows) {
            int xp = s.getXp() != null ? s.getXp() : 0;
            // Standard competition ranking (1, 1, 3): rank = count(students with strictly higher XP) + 1
            int rank = rankByXpCache.computeIfAbsent(xp, v -> (int) studentRepo.countByXpGreaterThan(v) + 1);
            entries.add(LeaderboardEntryDto.builder()
                    .rank(rank)
                    .displayName(toSafeDisplayName(s.getName()))
                    .xp(xp)
                    .level(s.getLevel() != null ? s.getLevel() : 1)
                    .avatar(s.getAvatar() != null ? s.getAvatar() : "boy")
                    .profileFrame(s.getProfileFrame() != null ? s.getProfileFrame() : "none")
                    .build());
        }
        return entries;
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
