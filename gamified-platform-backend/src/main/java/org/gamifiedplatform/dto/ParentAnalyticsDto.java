package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParentAnalyticsDto {
    private String childName;
    private int childLevel;
    private int childXp;
    private int childCoins;
    private int currentStreak;
    private int completedLessons;
    private int totalLessons;
    private double averageScore;
    private double estimatedLearningHours;
    private List<Map<String, Object>> weeklyProgress;
    private List<Map<String, Object>> recentAchievements;
    private List<Map<String, Object>> subjectBreakdown;
    private List<String> strengthAreas;
    private List<String> improvementAreas;
}
