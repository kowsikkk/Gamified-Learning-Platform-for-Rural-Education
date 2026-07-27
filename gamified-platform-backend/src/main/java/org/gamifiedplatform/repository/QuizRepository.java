package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    List<Quiz> findByLesson_LessonId(Long lessonId);
}
