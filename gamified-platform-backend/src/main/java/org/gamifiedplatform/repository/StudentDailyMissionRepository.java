package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentDailyMission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StudentDailyMissionRepository extends JpaRepository<StudentDailyMission, Long> {
    List<StudentDailyMission> findByStudent_StudentIdAndMissionDate(Long studentId, LocalDate missionDate);
    Optional<StudentDailyMission> findByStudent_StudentIdAndMission_MissionIdAndMissionDate(Long studentId, Long missionId, LocalDate missionDate);
}
