package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.StudentInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentInventoryRepository extends JpaRepository<StudentInventory, Long> {
    List<StudentInventory> findByStudent_StudentId(Long studentId);
    Optional<StudentInventory> findByStudent_StudentIdAndItem_ItemId(Long studentId, Long itemId);
    boolean existsByStudent_StudentIdAndItem_ItemId(Long studentId, Long itemId);
    Optional<StudentInventory> findByStudent_StudentIdAndItem_CategoryAndIsEquippedTrue(Long studentId, String category);
}
