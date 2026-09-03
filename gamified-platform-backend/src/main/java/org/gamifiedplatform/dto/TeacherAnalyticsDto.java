package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeacherAnalyticsDto {
    private double classAverageScore;
    private int totalStudentsEnrolled;
    private int totalLessonsPublished;
    private int totalQuizzesAttempted;
    private int averageCompletionTimeSeconds;
    private List<Map<String, Object>> topStudents;
    private List<Map<String, Object>> weakLessons;
    private List<Map<String, Object>> strongLessons;
    private Map<String, Integer> gameTypeStats;
    private List<Map<String, Object>> recentActivity;
}
