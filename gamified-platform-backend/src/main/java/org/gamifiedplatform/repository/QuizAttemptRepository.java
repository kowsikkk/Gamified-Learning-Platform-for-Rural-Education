package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    Optional<QuizAttempt> findByAttemptId(String attemptId);
    boolean existsByAttemptId(String attemptId);
    List<QuizAttempt> findByStudent_StudentIdOrderByCreatedAtDesc(Long studentId);
    List<QuizAttempt> findByStudent_StudentIdAndLesson_LessonIdOrderByCreatedAtDesc(Long studentId, Long lessonId);
    List<QuizAttempt> findByLesson_LessonIdIn(List<Long> lessonIds);
}
