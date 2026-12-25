package org.gamifiedplatform.service;

import org.gamifiedplatform.dto.StudentClusteringReportDto;
import org.gamifiedplatform.service.StudentClusteringService.StudentFeatureVector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests using clearly labeled SYNTHETIC student feature vectors to verify
 * K-Means determinism, Euclidean clustering, convergence, disclaimer, and insufficient-data handling.
 */
class StudentClusteringServiceTest {

    private final StudentClusteringService clusteringService =
            new StudentClusteringService(null, null, null, null, null, null);

    @Test
    void syntheticThreeGroups_ConvergesDeterministicallyIntoThreeOrderedClusters() {
        List<StudentFeatureVector> synthetic = List.of(
                new StudentFeatureVector(1L, "S1", "5", new double[]{0.20, 0.15, 0.25, 0.10, 0.20}),
                new StudentFeatureVector(2L, "S2", "5", new double[]{0.25, 0.20, 0.20, 0.15, 0.22}),
                new StudentFeatureVector(3L, "S3", "5", new double[]{0.55, 0.50, 0.60, 0.50, 0.55}),
                new StudentFeatureVector(4L, "S4", "5", new double[]{0.60, 0.55, 0.58, 0.52, 0.60}),
                new StudentFeatureVector(5L, "S5", "5", new double[]{0.92, 0.90, 0.95, 0.88, 0.94}),
                new StudentFeatureVector(6L, "S6", "5", new double[]{0.88, 0.95, 0.90, 0.92, 0.91})
        );

        StudentClusteringReportDto run1 = clusteringService.runKMeans(synthetic, 3, true);
        StudentClusteringReportDto run2 = clusteringService.runKMeans(synthetic, 3, true);

        assertEquals("CONVERGED", run1.getStatus());
        assertTrue(run1.isConverged());
        assertEquals(3, run1.getActualClusters());
        assertEquals(6, run1.getTotalStudentsAnalyzed());
        assertEquals(run1.getInertia(), run2.getInertia(), 0.0001, "Initialization must be reproducible");
        assertTrue(run1.getDisclaimer().toLowerCase().contains("temporary"));

        assertEquals("Needs Additional Practice", run1.getClusters().get(0).getPatternLabel());
        assertEquals("Steady Learner", run1.getClusters().get(1).getPatternLabel());
        assertEquals("Ready for Advanced Content", run1.getClusters().get(2).getPatternLabel());
        assertEquals(2, run1.getClusters().get(0).getStudentCount());
        assertEquals(2, run1.getClusters().get(1).getStudentCount());
        assertEquals(2, run1.getClusters().get(2).getStudentCount());
    }

    @Test
    void insufficientStudents_ReturnsInsufficientDataGracefully() {
        List<StudentFeatureVector> tiny = List.of(
                new StudentFeatureVector(1L, "S1", "5", new double[]{0.5, 0.5, 0.5, 0.5, 0.5}),
                new StudentFeatureVector(2L, "S2", "5", new double[]{0.8, 0.8, 0.8, 0.8, 0.8})
        );
        StudentClusteringReportDto report = clusteringService.runKMeans(tiny, 3, true);
        assertEquals("INSUFFICIENT_DATA", report.getStatus());
        assertEquals(0, report.getActualClusters());
        assertTrue(report.getClusters().isEmpty());
    }
}
