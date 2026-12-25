package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentClusterDto {
    private int clusterId;
    private String patternLabel; // Temporary supportive learning pattern label (not permanent ability)
    private String recommendedAction;
    private int studentCount;
    private Map<String, Double> centroidFeatures;
    private List<Map<String, Object>> students; // Teacher-scoped authorized student summaries only
}
