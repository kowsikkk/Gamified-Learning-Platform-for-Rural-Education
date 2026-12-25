package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.CourseRequest;
import org.gamifiedplatform.entity.Course;
import org.gamifiedplatform.entity.Teacher;
import org.gamifiedplatform.repository.CourseRepository;
import org.gamifiedplatform.repository.TeacherRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepo;
    private final TeacherRepository teacherRepo;

    public Course create(CourseRequest req, String teacherEmail) {
        Teacher teacher = teacherRepo.findByEmail(teacherEmail)
                .orElseThrow(() -> new RuntimeException("Teacher not found"));
        Course course = Course.builder()
                .title(req.getTitle().trim())
                .description(req.getDescription())
                .difficulty(normalizeDifficulty(req.getDifficulty()))
                .grade(req.getGrade())
                .teacher(teacher)
                .build();
        return courseRepo.save(course);
    }

    public List<Course> getAll() {
        return courseRepo.findAll();
    }

    public List<Course> getByTeacherEmail(String teacherEmail) {
        Teacher teacher = teacherRepo.findByEmail(teacherEmail)
                .orElseThrow(() -> new RuntimeException("Teacher not found"));
        return courseRepo.findByTeacher_TeacherId(teacher.getTeacherId());
    }

    public List<Course> getByGrade(Integer grade) {
        return courseRepo.findByGrade(grade);
    }

    public Course getById(Long id) {
        return courseRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Course not found: " + id));
    }

    public void assertCanManageCourse(Authentication auth, Course course) {
        if (auth == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAdmin) return;

        if (course.getTeacher() == null || course.getTeacher().getEmail() == null
                || !course.getTeacher().getEmail().equalsIgnoreCase(auth.getName())) {
            throw new AccessDeniedException("Teachers may only manage their own assigned courses");
        }
    }

    public Course update(Long id, CourseRequest req) {
        Course course = getById(id);
        course.setTitle(req.getTitle().trim());
        course.setDescription(req.getDescription());
        course.setDifficulty(normalizeDifficulty(req.getDifficulty()));
        if (req.getGrade() != null) {
            course.setGrade(req.getGrade());
        }
        return courseRepo.save(course);
    }

    public void delete(Long id) {
        courseRepo.deleteById(id);
    }

    public static String normalizeDifficulty(String difficulty) {
        if (difficulty == null || difficulty.isBlank()) return "EASY";
        String upper = difficulty.trim().toUpperCase();
        return switch (upper) {
            case "EASY", "MEDIUM", "HARD" -> upper;
            default -> throw new IllegalArgumentException("Difficulty must be EASY, MEDIUM, or HARD");
        };
    }
}
