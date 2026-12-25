package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentKnowledgeState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentKnowledgeStateRepository extends JpaRepository<StudentKnowledgeState, Long> {
    Optional<StudentKnowledgeState> findByStudent_StudentIdAndTopicKey(Long studentId, String topicKey);
    List<StudentKnowledgeState> findByStudent_StudentIdOrderByUpdatedAtDesc(Long studentId);
    List<StudentKnowledgeState> findByLesson_LessonIdIn(List<Long> lessonIds);
}
