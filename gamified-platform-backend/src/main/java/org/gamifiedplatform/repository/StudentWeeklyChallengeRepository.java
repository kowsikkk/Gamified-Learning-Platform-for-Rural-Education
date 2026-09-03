package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentWeeklyChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StudentWeeklyChallengeRepository extends JpaRepository<StudentWeeklyChallenge, Long> {
    List<StudentWeeklyChallenge> findByStudent_StudentIdAndWeekStartDate(Long studentId, LocalDate weekStartDate);
    Optional<StudentWeeklyChallenge> findByStudent_StudentIdAndChallenge_ChallengeIdAndWeekStartDate(Long studentId, Long challengeId, LocalDate weekStartDate);
}
