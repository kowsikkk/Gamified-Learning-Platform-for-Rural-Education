package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentAchievement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentAchievementRepository extends JpaRepository<StudentAchievement, Long> {
    List<StudentAchievement> findByStudent_StudentId(Long studentId);
    Optional<StudentAchievement> findByStudent_StudentIdAndAchievement_AchievementId(Long studentId, Long achievementId);
    Optional<StudentAchievement> findByStudent_StudentIdAndAchievement_Code(Long studentId, String code);
    boolean existsByStudent_StudentIdAndAchievement_CodeAndUnlockedTrue(Long studentId, String code);
}
