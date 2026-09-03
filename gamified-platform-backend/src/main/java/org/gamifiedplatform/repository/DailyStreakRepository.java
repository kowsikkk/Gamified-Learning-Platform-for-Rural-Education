package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.DailyStreak;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DailyStreakRepository extends JpaRepository<DailyStreak, Long> {
    Optional<DailyStreak> findByStudent_StudentId(Long studentId);
}
