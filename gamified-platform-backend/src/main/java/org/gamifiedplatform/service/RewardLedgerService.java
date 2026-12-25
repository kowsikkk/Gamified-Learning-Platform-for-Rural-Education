package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.RewardTransaction;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.RewardTransactionRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RewardLedgerService {

    private final RewardTransactionRepository ledgerRepo;
    private final StudentRepository studentRepo;

    /**
     * Atomically records an idempotent reward credit/debit and updates student balance + level.
     * Returns true if applied, false if the idempotencyKey was already processed.
     */
    @Transactional
    public boolean applyReward(Student student,
                               String idempotencyKey,
                               String sourceType,
                               String sourceId,
                               int xpDelta,
                               int coinsDelta,
                               String reason) {
        if (ledgerRepo.existsByIdempotencyKey(idempotencyKey)) {
            return false;
        }

        int currentXp = student.getXp() != null ? student.getXp() : 0;
        int currentCoins = student.getCoins() != null ? student.getCoins() : 0;
        int newXp = Math.max(0, currentXp + xpDelta);
        int newCoins = Math.max(0, currentCoins + coinsDelta);

        student.setXp(newXp);
        student.setCoins(newCoins);
        student.setLevel(Math.max(1, newXp / 100 + 1));
        studentRepo.save(student);

        ledgerRepo.save(RewardTransaction.builder()
                .idempotencyKey(idempotencyKey)
                .student(student)
                .sourceType(sourceType)
                .sourceId(sourceId)
                .xpDelta(xpDelta)
                .coinsDelta(coinsDelta)
                .reason(reason)
                .build());
        return true;
    }
}
