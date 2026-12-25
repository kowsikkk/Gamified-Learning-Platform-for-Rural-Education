package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentClusteringReportDto {
    private String status; // CONVERGED, MAX_ITERATIONS_REACHED, INSUFFICIENT_DATA
    private int requestedClusters;
    private int actualClusters;
    private int totalStudentsAnalyzed;
    private int iterationsRun;
    private boolean converged;
    private double inertia; // Sum of squared Euclidean distances (lower = tighter clusters)
    private List<String> featureNames;
    private String initializationMethod;
    private String disclaimer;
    private List<StudentClusterDto> clusters;
}
