package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentBadge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StudentBadgeRepository extends JpaRepository<StudentBadge, Long> {
    List<StudentBadge> findByStudent_StudentId(Long studentId);
    boolean existsByStudent_StudentIdAndBadge_BadgeName(Long studentId, String badgeName);
}
