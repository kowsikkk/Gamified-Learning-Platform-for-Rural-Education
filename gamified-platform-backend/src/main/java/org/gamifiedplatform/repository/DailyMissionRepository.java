package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.DailyMission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DailyMissionRepository extends JpaRepository<DailyMission, Long> {
    Optional<DailyMission> findByMissionCode(String missionCode);
}
