package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.AIChatHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AIChatHistoryRepository extends JpaRepository<AIChatHistory, Long> {
    List<AIChatHistory> findByStudent_StudentIdOrderByCreatedAtDesc(Long studentId);
    List<AIChatHistory> findByStudent_StudentIdAndLesson_LessonIdOrderByCreatedAtAsc(Long studentId, Long lessonId);
    List<AIChatHistory> findTop20ByStudent_StudentIdOrderByCreatedAtDesc(Long studentId);
}
