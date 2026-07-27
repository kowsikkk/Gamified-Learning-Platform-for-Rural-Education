package org.gamifiedplatform.controller;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class LeaderboardController {

    private final StudentService studentService;

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<Student>>> getLeaderboard() {
        List<Student> sorted = studentService.getAllStudents().stream()
                .sorted(Comparator.comparingInt(Student::getXp).reversed())
                .toList();
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard fetched", sorted));
    }
}
