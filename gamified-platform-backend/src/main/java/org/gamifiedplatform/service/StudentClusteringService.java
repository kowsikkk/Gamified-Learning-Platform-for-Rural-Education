package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.StudentClusterDto;
import org.gamifiedplatform.dto.StudentClusteringReportDto;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * K-Means clustering service for student learning pattern analysis.
 *
 * Normalized features in [0.0, 1.0]:
 *   0: quizAccuracy          (mean best quiz score / 100)
 *   1: lessonCompletionRate  (distinct completed lessons / eligible grade lessons)
 *   2: gamePerformance       (mean game history score / 100)
 *   3: learningConsistency   (active days in trailing 14 days / 14, boosted gently by streak)
 *   4: recentProgress        (mean score of latest 3 attempts / 100)
 *
 * Properties:
 * - Deterministic farthest-first (deterministic k-means++) centroid initialization.
 * - Euclidean distance assignment & centroid recalculation until maxShift < epsilon.
 * - Explicit empty-cluster recovery (reassigns farthest observation).
 * - Explicit insufficient-data handling when student count < k.
 * - Clusters represent temporary learning patterns, NEVER permanent ability labels.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentClusteringService {

    public static final List<String> FEATURE_NAMES = List.of(
            "quizAccuracy",
            "lessonCompletionRate",
            "gamePerformance",
            "learningConsistency",
            "recentProgress"
    );

    private static final String DISCLAIMER =
            "These clusters reflect temporary learning patterns from currently recorded activity, not permanent student ability.";

    private final ProgressRepository progressRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final CourseRepository courseRepo;
    private final DailyStreakRepository dailyStreakRepo;
    private final StudentAccessService studentAccessService;
    private final StudentRepository studentRepo;

    @Value("${kmeans.clusters:3}")
    private int defaultClusters = 3;

    @Value("${kmeans.max-iterations:50}")
    private int maxIterations = 50;

    @Value("${kmeans.epsilon:0.001}")
    private double epsilon = 0.001;

    @Value("${kmeans.min-students:3}")
    private int minStudents = 3;

    public StudentClusteringReportDto clusterForTeacher(String teacherEmail, Integer requestedK) {
        List<Student> authorized = studentAccessService.getAuthorizedStudentsForTeacher(teacherEmail);
        return clusterStudents(authorized, resolveK(requestedK), true);
    }

    public StudentClusteringReportDto clusterForAdmin(Integer requestedK) {
        List<Student> all = studentRepo.findAll();
        return clusterStudents(all, resolveK(requestedK), true);
    }

    public StudentClusteringReportDto clusterStudents(List<Student> students, int k, boolean includeStudentSummaries) {
        if (students == null || students.size() < Math.max(k, minStudents)) {
            int count = students != null ? students.size() : 0;
            return StudentClusteringReportDto.builder()
                    .status("INSUFFICIENT_DATA")
                    .requestedClusters(k)
                    .actualClusters(0)
                    .totalStudentsAnalyzed(count)
                    .iterationsRun(0)
                    .converged(false)
                    .inertia(0.0)
                    .featureNames(FEATURE_NAMES)
                    .initializationMethod("DeterministicFarthestFirst")
                    .disclaimer(DISCLAIMER + " At least " + Math.max(k, minStudents) + " students are required to form " + k + " meaningful clusters.")
                    .clusters(List.of())
                    .build();
        }

        List<Course> allCourses = courseRepo.findAll();
        List<StudentFeatureVector> vectors = students.stream()
                .sorted(Comparator.comparing(s -> s.getStudentId() != null ? s.getStudentId() : 0L))
                .map(s -> extractFeatures(s, allCourses))
                .toList();

        return runKMeans(vectors, k, includeStudentSummaries);
    }

    /**
     * Core deterministic K-Means algorithm (directly unit-testable on synthetic feature vectors).
     */
    public StudentClusteringReportDto runKMeans(List<StudentFeatureVector> vectors, int k, boolean includeStudentSummaries) {
        int n = vectors.size();
        int dims = FEATURE_NAMES.size();
        int safeK = Math.max(1, k);

        if (n < safeK) {
            return StudentClusteringReportDto.builder()
                    .status("INSUFFICIENT_DATA")
                    .requestedClusters(k)
                    .actualClusters(0)
                    .totalStudentsAnalyzed(n)
                    .iterationsRun(0)
                    .converged(false)
                    .inertia(0.0)
                    .featureNames(FEATURE_NAMES)
                    .initializationMethod("DeterministicFarthestFirst")
                    .disclaimer(DISCLAIMER + " At least " + safeK + " students are required to form " + safeK + " meaningful clusters.")
                    .clusters(List.of())
                    .build();
        }

        // 1. Deterministic farthest-first centroid initialization (seed = student with lowest composite score)
        double[][] centroids = initializeCentroidsDeterministic(vectors, safeK, dims);
        int[] assignments = new int[n];
        Arrays.fill(assignments, -1);

        boolean converged = false;
        int iterations = 0;

        for (int iter = 1; iter <= Math.max(1, maxIterations); iter++) {
            iterations = iter;
            boolean changed = false;

            // 2. Assign each student to nearest centroid via Euclidean distance
            for (int i = 0; i < n; i++) {
                int bestCluster = findNearestCluster(vectors.get(i).features(), centroids);
                if (assignments[i] != bestCluster) {
                    assignments[i] = bestCluster;
                    changed = true;
                }
            }

            // 3. Handle empty clusters by moving the farthest observation into any empty cluster
            handleEmptyClusters(vectors, assignments, centroids, safeK);

            // 4. Recalculate centroids
            double maxShift = 0.0;
            for (int c = 0; c < safeK; c++) {
                double[] newCentroid = new double[dims];
                int count = 0;
                for (int i = 0; i < n; i++) {
                    if (assignments[i] == c) {
                        double[] f = vectors.get(i).features();
                        for (int d = 0; d < dims; d++) newCentroid[d] += f[d];
                        count++;
                    }
                }
                if (count > 0) {
                    for (int d = 0; d < dims; d++) newCentroid[d] /= count;
                    double shift = euclideanDistance(centroids[c], newCentroid);
                    maxShift = Math.max(maxShift, shift);
                    centroids[c] = newCentroid;
                }
            }

            if (!changed || maxShift < epsilon) {
                converged = true;
                break;
            }
        }

        // 5. Compute total inertia (sum of squared Euclidean distances)
        double inertia = 0.0;
        for (int i = 0; i < n; i++) {
            double dist = euclideanDistance(vectors.get(i).features(), centroids[assignments[i]]);
            inertia += dist * dist;
        }

        // 6. Group members & sort clusters ascending by mean composite centroid score
        List<ClusterBucket> buckets = new ArrayList<>();
        for (int c = 0; c < safeK; c++) {
            List<StudentFeatureVector> members = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (assignments[i] == c) members.add(vectors.get(i));
            }
            buckets.add(new ClusterBucket(c, centroids[c], meanValue(centroids[c]), members));
        }
        buckets.sort(Comparator.comparingDouble(ClusterBucket::meanScore));

        List<StudentClusterDto> clusterDtos = new ArrayList<>();
        for (int rankIdx = 0; rankIdx < buckets.size(); rankIdx++) {
            ClusterBucket b = buckets.get(rankIdx);
            PatternMeta meta = interpretCluster(rankIdx, buckets.size(), b.meanScore());
            Map<String, Double> centroidMap = new LinkedHashMap<>();
            for (int d = 0; d < dims; d++) {
                centroidMap.put(FEATURE_NAMES.get(d), roundPct(b.centroid()[d]));
            }

            List<Map<String, Object>> memberList = new ArrayList<>();
            if (includeStudentSummaries) {
                for (StudentFeatureVector mv : b.members()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("studentId", mv.studentId());
                    row.put("name", mv.name());
                    row.put("studentClass", mv.studentClass());
                    row.put("quizAccuracy", roundPct(mv.features()[0]));
                    row.put("completionRate", roundPct(mv.features()[1]));
                    row.put("learningConsistency", roundPct(mv.features()[3]));
                    memberList.add(row);
                }
            }

            clusterDtos.add(StudentClusterDto.builder()
                    .clusterId(rankIdx + 1)
                    .patternLabel(meta.label())
                    .recommendedAction(meta.action())
                    .studentCount(b.members().size())
                    .centroidFeatures(centroidMap)
                    .students(memberList)
                    .build());
        }

        return StudentClusteringReportDto.builder()
                .status(converged ? "CONVERGED" : "MAX_ITERATIONS_REACHED")
                .requestedClusters(k)
                .actualClusters(clusterDtos.size())
                .totalStudentsAnalyzed(n)
                .iterationsRun(iterations)
                .converged(converged)
                .inertia(Math.round(inertia * 10000.0) / 10000.0)
                .featureNames(FEATURE_NAMES)
                .initializationMethod("DeterministicFarthestFirst")
                .disclaimer(DISCLAIMER)
                .clusters(clusterDtos)
                .build();
    }

    private StudentFeatureVector extractFeatures(Student student, List<Course> allCourses) {
        Long sid = student.getStudentId();
        List<Progress> progressList = progressRepo.findByStudent_StudentId(sid);
        List<GameHistory> games = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(sid);

        double quizAccuracy = progressList.stream()
                .map(p -> p.getBestScore() != null ? p.getBestScore() : p.getScore())
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0.0) / 100.0;

        Integer grade = StudentAccessService.extractGrade(student.getStudentClass());
        long totalEligible = allCourses.stream()
                .filter(c -> grade == null || c.getGrade() == null || c.getGrade().equals(grade))
                .mapToLong(c -> c.getLessons() != null ? c.getLessons().size() : 0)
                .sum();
        long completedDistinct = progressList.stream()
                .filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus()) && p.getLesson() != null)
                .map(p -> p.getLesson().getLessonId())
                .distinct()
                .count();
        double completionRate = totalEligible > 0 ? Math.min(1.0, (double) completedDistinct / totalEligible) : 0.0;

        double gamePerf = games.stream()
                .map(GameHistory::getScore)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(quizAccuracy * 100.0) / 100.0;

        LocalDate cutoff = LocalDate.now().minusDays(13);
        Set<LocalDate> activeDays = new HashSet<>();
        progressList.stream()
                .map(Progress::getCompletedAt)
                .filter(Objects::nonNull)
                .map(java.time.LocalDateTime::toLocalDate)
                .filter(d -> !d.isBefore(cutoff))
                .forEach(activeDays::add);
        games.stream()
                .map(GameHistory::getPlayedAt)
                .filter(Objects::nonNull)
                .map(java.time.LocalDateTime::toLocalDate)
                .filter(d -> !d.isBefore(cutoff))
                .forEach(activeDays::add);
        int streak = dailyStreakRepo.findByStudent_StudentId(sid)
                .map(ds -> ds.getCurrentStreak() != null ? ds.getCurrentStreak() : 0)
                .orElse(0);
        double consistency = Math.min(1.0, (activeDays.size() / 14.0) * 0.7 + Math.min(1.0, streak / 7.0) * 0.3);

        double recentProgress = games.stream()
                .limit(3)
                .map(GameHistory::getScore)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(quizAccuracy * 100.0) / 100.0;

        double[] features = new double[]{
                clamp01(quizAccuracy),
                clamp01(completionRate),
                clamp01(gamePerf),
                clamp01(consistency),
                clamp01(recentProgress)
        };
        return new StudentFeatureVector(sid, student.getName() != null ? student.getName() : "Student",
                student.getStudentClass() != null ? student.getStudentClass() : "—", features);
    }

    private double[][] initializeCentroidsDeterministic(List<StudentFeatureVector> vectors, int k, int dims) {
        double[][] centroids = new double[k][dims];
        // Pick lowest composite-score vector first (stable deterministic anchor)
        int firstIdx = 0;
        double lowestMean = Double.MAX_VALUE;
        for (int i = 0; i < vectors.size(); i++) {
            double m = meanValue(vectors.get(i).features());
            if (m < lowestMean) {
                lowestMean = m;
                firstIdx = i;
            }
        }
        centroids[0] = vectors.get(firstIdx).features().clone();

        Set<Integer> chosen = new HashSet<>();
        chosen.add(firstIdx);

        for (int c = 1; c < k; c++) {
            int farthestIdx = -1;
            double maxMinDist = -1.0;
            for (int i = 0; i < vectors.size(); i++) {
                if (chosen.contains(i)) continue;
                double minDist = Double.MAX_VALUE;
                for (int prev = 0; prev < c; prev++) {
                    double d = euclideanDistance(vectors.get(i).features(), centroids[prev]);
                    if (d < minDist) minDist = d;
                }
                if (minDist > maxMinDist) {
                    maxMinDist = minDist;
                    farthestIdx = i;
                }
            }
            if (farthestIdx < 0) farthestIdx = c % vectors.size();
            chosen.add(farthestIdx);
            centroids[c] = vectors.get(farthestIdx).features().clone();
        }
        return centroids;
    }

    private void handleEmptyClusters(List<StudentFeatureVector> vectors, int[] assignments, double[][] centroids, int k) {
        int[] counts = new int[k];
        for (int a : assignments) {
            if (a >= 0 && a < k) counts[a]++;
        }
        for (int c = 0; c < k; c++) {
            if (counts[c] > 0) continue;
            // Reassign the point farthest from its current centroid (from a cluster with > 1 member)
            int farthestIdx = -1;
            double maxDist = -1.0;
            for (int i = 0; i < vectors.size(); i++) {
                if (counts[assignments[i]] <= 1) continue;
                double d = euclideanDistance(vectors.get(i).features(), centroids[assignments[i]]);
                if (d > maxDist) {
                    maxDist = d;
                    farthestIdx = i;
                }
            }
            if (farthestIdx >= 0) {
                counts[assignments[farthestIdx]]--;
                assignments[farthestIdx] = c;
                counts[c]++;
                centroids[c] = vectors.get(farthestIdx).features().clone();
            }
        }
    }

    private int findNearestCluster(double[] point, double[][] centroids) {
        int best = 0;
        double bestDist = Double.MAX_VALUE;
        for (int c = 0; c < centroids.length; c++) {
            double d = euclideanDistance(point, centroids[c]);
            if (d < bestDist) {
                bestDist = d;
                best = c;
            }
        }
        return best;
    }

    public double euclideanDistance(double[] a, double[] b) {
        double sum = 0.0;
        for (int i = 0; i < a.length; i++) {
            double diff = a[i] - b[i];
            sum += diff * diff;
        }
        return Math.sqrt(sum);
    }

    private PatternMeta interpretCluster(int sortedRankIdx, int totalClusters, double meanScore) {
        if (totalClusters == 3) {
            return switch (sortedRankIdx) {
                case 0 -> new PatternMeta(
                        "Needs Additional Practice",
                        "Provide foundational revision, guided examples, and Easy-level exercises.");
                case 1 -> new PatternMeta(
                        "Steady Learner",
                        "Maintain momentum with Medium-level challenges and regular spaced revision.");
                default -> new PatternMeta(
                        "Ready for Advanced Content",
                        "Offer Hard-level enrichment quests and deeper problem-solving tasks.");
            };
        }
        if (meanScore < 0.45) {
            return new PatternMeta("Needs Additional Practice", "Assign guided foundational practice.");
        }
        if (meanScore >= 0.72) {
            return new PatternMeta("Ready for Advanced Content", "Introduce advanced enrichment content.");
        }
        return new PatternMeta("Steady Learner", "Continue steady progression with targeted review.");
    }

    private int resolveK(Integer requestedK) {
        int k = requestedK != null ? requestedK : defaultClusters;
        return Math.max(2, Math.min(6, k));
    }

    private double meanValue(double[] v) {
        if (v.length == 0) return 0.0;
        double sum = 0.0;
        for (double x : v) sum += x;
        return sum / v.length;
    }

    private double roundPct(double norm01) {
        return Math.round(clamp01(norm01) * 1000.0) / 10.0;
    }

    private double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    public record StudentFeatureVector(Long studentId, String name, String studentClass, double[] features) {}
    private record ClusterBucket(int originalIndex, double[] centroid, double meanScore, List<StudentFeatureVector> members) {}
    private record PatternMeta(String label, String action) {}
}
