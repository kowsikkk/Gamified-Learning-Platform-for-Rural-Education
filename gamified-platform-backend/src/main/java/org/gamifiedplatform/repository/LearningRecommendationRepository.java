package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.LearningRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LearningRecommendationRepository extends JpaRepository<LearningRecommendation, Long> {
    List<LearningRecommendation> findByStudent_StudentIdOrderByPriorityDescCreatedAtDesc(Long studentId);
    List<LearningRecommendation> findByStudent_StudentId(Long studentId);
    void deleteByStudent_StudentId(Long studentId);
}
