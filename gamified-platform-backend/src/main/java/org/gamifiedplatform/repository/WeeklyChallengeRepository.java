package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.WeeklyChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WeeklyChallengeRepository extends JpaRepository<WeeklyChallenge, Long> {
    Optional<WeeklyChallenge> findByChallengeCode(String code);
}
