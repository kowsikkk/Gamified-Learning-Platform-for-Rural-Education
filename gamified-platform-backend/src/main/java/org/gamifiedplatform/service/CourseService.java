package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.CourseRequest;
import org.gamifiedplatform.entity.Course;
import org.gamifiedplatform.entity.Teacher;
import org.gamifiedplatform.repository.CourseRepository;
import org.gamifiedplatform.repository.TeacherRepository;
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
                .title(req.getTitle())
                .description(req.getDescription())
                .difficulty(req.getDifficulty())
                .grade(req.getGrade())
                .teacher(teacher)
                .build();
        return courseRepo.save(course);
    }

    public List<Course> getAll() {
        return courseRepo.findAll();
    }

    public List<Course> getByGrade(Integer grade) {
        return courseRepo.findByGrade(grade);
    }

    public Course getById(Long id) {
        return courseRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Course not found: " + id));
    }

    public Course update(Long id, CourseRequest req) {
        Course course = getById(id);
        course.setTitle(req.getTitle());
        course.setDescription(req.getDescription());
        course.setDifficulty(req.getDifficulty());
        return courseRepo.save(course);
    }

    public void delete(Long id) {
        courseRepo.deleteById(id);
    }
}
