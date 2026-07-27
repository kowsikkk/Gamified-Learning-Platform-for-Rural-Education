package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findByTeacher_TeacherId(Long teacherId);
    List<Course> findByGrade(Integer grade);
}
