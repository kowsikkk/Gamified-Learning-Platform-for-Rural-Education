package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.GameHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface GameHistoryRepository extends JpaRepository<GameHistory, Long> {
    List<GameHistory> findByStudent_StudentIdOrderByPlayedAtDesc(Long studentId);
    long countByStudent_StudentId(Long studentId);
}
