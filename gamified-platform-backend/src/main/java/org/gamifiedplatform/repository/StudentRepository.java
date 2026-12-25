package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Student> findAllByParent_ParentIdOrderByStudentIdAsc(Long parentId);
    Optional<Student> findFirstByParent_ParentIdOrderByStudentIdAsc(Long parentId);

    // Database-level deterministic leaderboard sorting & competition ranking
    Page<Student> findAllByOrderByXpDescLevelDescStudentIdAsc(Pageable pageable);
    long countByXpGreaterThan(Integer xp);

    /** Backward-compatible helper that remains safe when a parent has multiple linked children. */
    default Optional<Student> findByParent_ParentId(Long parentId) {
        return findFirstByParent_ParentIdOrderByStudentIdAsc(parentId);
    }
}
