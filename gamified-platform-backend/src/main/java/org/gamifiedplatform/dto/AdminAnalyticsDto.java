package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminAnalyticsDto {
    private long totalStudents;
    private long totalTeachers;
    private long totalParents;
    private long totalCourses;
    private long totalLessons;
    private long totalGamesPlayed;
    private long totalLessonsCompleted;
    private double averagePlatformXp;
    private double averagePlatformScore;
    private List<Map<String, Object>> villageDistribution;
    private List<Map<String, Object>> gradeDistribution;
    private List<Map<String, Object>> monthlyGrowth;
    private List<Map<String, Object>> topPerformingSchools;
}
