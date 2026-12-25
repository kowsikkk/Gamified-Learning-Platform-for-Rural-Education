package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.RewardTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RewardTransactionRepository extends JpaRepository<RewardTransaction, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    List<RewardTransaction> findByStudent_StudentIdOrderByCreatedAtDesc(Long studentId);
}
