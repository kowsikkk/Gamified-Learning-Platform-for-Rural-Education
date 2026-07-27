package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final StudentRepository studentRepo;
    private final TeacherRepository teacherRepo;
    private final CourseRepository courseRepo;
    private final QuizRepository quizRepo;
    private final ProgressRepository progressRepo;
    private final BadgeRepository badgeRepo;
    private final ParentRepository parentRepo;
    private final LessonRepository lessonRepo;

    public Map<String, Object> getDashboardStats() {
        long totalStudents = studentRepo.count();
        long totalTeachers = teacherRepo.count();
        long totalCourses = courseRepo.count();
        long totalQuizzes = quizRepo.count();
        long totalLessons = lessonRepo.count();
        long totalParents = parentRepo.count();

        List<Progress> completed = progressRepo.findByStatus("COMPLETED");
        double avgScore = completed.stream()
                .filter(p -> p.getScore() != null)
                .mapToInt(Progress::getScore)
                .average().orElse(0.0);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalStudents", totalStudents);
        stats.put("totalTeachers", totalTeachers);
        stats.put("totalCourses", totalCourses);
        stats.put("totalQuizzes", totalQuizzes);
        stats.put("totalLessons", totalLessons);
        stats.put("totalParents", totalParents);
        stats.put("averageScore", Math.round(avgScore * 10.0) / 10.0);
        return stats;
    }

    public List<Map<String, Object>> getVillageReport() {
        List<Student> students = studentRepo.findAll();
        Map<String, List<Student>> byVillage = students.stream()
                .filter(s -> s.getVillage() != null && !s.getVillage().isBlank())
                .collect(Collectors.groupingBy(Student::getVillage));

        List<Map<String, Object>> report = new ArrayList<>();
        for (Map.Entry<String, List<Student>> entry : byVillage.entrySet()) {
            List<Student> villageStudents = entry.getValue();
            double avgXp = villageStudents.stream().mapToInt(s -> s.getXp() != null ? s.getXp() : 0).average().orElse(0);

            List<Long> ids = villageStudents.stream().map(Student::getStudentId).toList();
            List<Progress> progresses = progressRepo.findAll().stream()
                    .filter(p -> p.getStudent() != null && ids.contains(p.getStudent().getStudentId()))
                    .toList();
            double avgScore = progresses.stream()
                    .filter(p -> p.getScore() != null)
                    .mapToInt(Progress::getScore)
                    .average().orElse(0.0);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("village", entry.getKey());
            row.put("studentCount", villageStudents.size());
            row.put("averageXp", Math.round(avgXp));
            row.put("averageScore", Math.round(avgScore * 10.0) / 10.0);
            report.add(row);
        }
        report.sort((a, b) -> Integer.compare((int) b.get("studentCount"), (int) a.get("studentCount")));
        return report;
    }

    public List<Map<String, Object>> getCourseReport() {
        List<Course> courses = courseRepo.findAll();
        List<Map<String, Object>> report = new ArrayList<>();
        for (Course c : courses) {
            long lessonCount = lessonRepo.findByCourse_CourseId(c.getCourseId()).size();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("courseId", c.getCourseId());
            row.put("title", c.getTitle());
            row.put("teacher", c.getTeacher() != null ? c.getTeacher().getName() : "N/A");
            row.put("difficulty", c.getDifficulty());
            row.put("lessonCount", lessonCount);
            report.add(row);
        }
        return report;
    }
}
