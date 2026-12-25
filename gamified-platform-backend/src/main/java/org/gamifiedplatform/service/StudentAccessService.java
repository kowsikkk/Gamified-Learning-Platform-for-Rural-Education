package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Enforces student-scoped authorization and resource ownership across AI, chat history,
 * recommendation, teacher analytics, and parent oversight endpoints.
 */
@Service
@RequiredArgsConstructor
public class StudentAccessService {

    private final StudentRepository studentRepo;
    private final ParentRepository parentRepo;
    private final TeacherRepository teacherRepo;
    private final CourseRepository courseRepo;
    private final ProgressRepository progressRepo;

    public void assertCanAccessStudent(Authentication auth, Long targetStudentId) {
        if (auth == null || !auth.isAuthenticated() || targetStudentId == null) {
            throw new AccessDeniedException("Authentication is required to access student data");
        }

        if (hasRole(auth, "ROLE_ADMIN")) {
            return;
        }

        if (hasRole(auth, "ROLE_TEACHER")) {
            if (!isStudentAuthorizedForTeacher(auth.getName(), targetStudentId)) {
                throw new AccessDeniedException("Teachers may only access students assigned to their courses");
            }
            return;
        }

        if (hasRole(auth, "ROLE_STUDENT")) {
            Student current = studentRepo.findByEmail(auth.getName())
                    .orElseThrow(() -> new AccessDeniedException("Authenticated student profile not found"));
            if (!targetStudentId.equals(current.getStudentId())) {
                throw new AccessDeniedException("Students may only access their own learning data");
            }
            return;
        }

        if (hasRole(auth, "ROLE_PARENT")) {
            Parent parent = parentRepo.findByEmail(auth.getName())
                    .orElseThrow(() -> new AccessDeniedException("Authenticated parent profile not found"));
            List<Student> children = studentRepo.findAllByParent_ParentIdOrderByStudentIdAsc(parent.getParentId());
            boolean linked = children.stream()
                    .anyMatch(c -> targetStudentId.equals(c.getStudentId()) && !Boolean.FALSE.equals(c.getParentLinkVerified()));
            if (!linked) {
                throw new AccessDeniedException("Parents may only access their own verified linked children");
            }
            return;
        }

        throw new AccessDeniedException("Insufficient permissions to access student data");
    }

    public boolean isStudentAuthorizedForTeacher(String teacherEmail, Long targetStudentId) {
        Teacher teacher = teacherRepo.findByEmail(teacherEmail).orElse(null);
        if (teacher == null) return false;

        List<Course> teacherCourses = courseRepo.findByTeacher_TeacherId(teacher.getTeacherId());
        if (teacherCourses.isEmpty()) return false;

        Student target = studentRepo.findById(targetStudentId).orElse(null);
        if (target == null) return false;

        Integer studentGrade = extractGrade(target.getStudentClass());
        boolean gradeMatches = studentGrade != null && teacherCourses.stream()
                .anyMatch(c -> c.getGrade() != null && c.getGrade().equals(studentGrade));
        if (gradeMatches) return true;

        Set<Long> teacherLessonIds = teacherCourses.stream()
                .filter(c -> c.getLessons() != null)
                .flatMap(c -> c.getLessons().stream())
                .map(Lesson::getLessonId)
                .collect(Collectors.toSet());
        if (teacherLessonIds.isEmpty()) return false;

        return progressRepo.findByStudent_StudentId(targetStudentId).stream()
                .anyMatch(p -> p.getLesson() != null && teacherLessonIds.contains(p.getLesson().getLessonId()));
    }

    public List<Student> getAuthorizedStudentsForTeacher(String teacherEmail) {
        Teacher teacher = teacherRepo.findByEmail(teacherEmail).orElse(null);
        if (teacher == null) return List.of();

        List<Course> teacherCourses = courseRepo.findByTeacher_TeacherId(teacher.getTeacherId());
        if (teacherCourses.isEmpty()) return List.of();

        Set<Integer> grades = teacherCourses.stream()
                .map(Course::getGrade)
                .filter(g -> g != null)
                .collect(Collectors.toSet());

        List<Long> lessonIds = teacherCourses.stream()
                .filter(c -> c.getLessons() != null)
                .flatMap(c -> c.getLessons().stream())
                .map(Lesson::getLessonId)
                .toList();

        Set<Long> studentIdsWithProgress = lessonIds.isEmpty() ? Set.of()
                : progressRepo.findByLesson_LessonIdIn(lessonIds).stream()
                        .filter(p -> p.getStudent() != null && p.getStudent().getStudentId() != null)
                        .map(p -> p.getStudent().getStudentId())
                        .collect(Collectors.toSet());

        return studentRepo.findAll().stream()
                .filter(s -> {
                    Integer sg = extractGrade(s.getStudentClass());
                    return (sg != null && grades.contains(sg)) || studentIdsWithProgress.contains(s.getStudentId());
                })
                .toList();
    }

    public static Integer extractGrade(String studentClass) {
        if (studentClass == null || studentClass.isBlank()) return null;
        try {
            String digits = studentClass.replaceAll("\\D", "");
            return digits.isEmpty() ? null : Integer.parseInt(digits);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
