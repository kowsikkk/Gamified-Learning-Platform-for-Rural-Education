package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.ai.engine.RecommendationEngine;
import org.gamifiedplatform.entity.LearningRecommendation;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.LearningRecommendationRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final RecommendationEngine recommendationEngine;
    private final LearningRecommendationRepository recommendationRepo;
    private final StudentRepository studentRepo;

    @Transactional
    public List<LearningRecommendation> getRecommendationsForStudent(Student student) {
        return refreshAndPersist(student);
    }

    @Transactional
    public List<LearningRecommendation> getRecommendationsByStudentId(Long studentId) {
        Student s = studentRepo.findById(studentId).orElse(null);
        if (s == null) return List.of();
        return refreshAndPersist(s);
    }

    private List<LearningRecommendation> refreshAndPersist(Student student) {
        List<LearningRecommendation> computed = recommendationEngine.computeRecommendations(student);
        recommendationRepo.deleteByStudent_StudentId(student.getStudentId());
        recommendationRepo.flush();
        return recommendationRepo.saveAll(computed);
    }
}
