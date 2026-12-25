package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Progress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProgressRepository extends JpaRepository<Progress, Long> {
    List<Progress> findByStudent_StudentId(Long studentId);
    long countByStatus(String status);
    List<Progress> findByStatus(String status);
    List<Progress> findByStudent_StudentIdAndLesson_LessonId(Long studentId, Long lessonId);
    List<Progress> findByLesson_LessonIdIn(List<Long> lessonIds);
}
