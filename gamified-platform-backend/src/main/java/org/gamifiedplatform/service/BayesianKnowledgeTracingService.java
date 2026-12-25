package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentKnowledgeState;
import org.gamifiedplatform.repository.StudentKnowledgeStateRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Standard Corbett & Anderson Bayesian Knowledge Tracing (BKT) engine.
 *
 * Update equations given previous mastery P(L_{t-1}) and binary question observation O_t:
 *
 *   If O_t = 1 (correct):
 *     P(L_{t-1} | O_t = 1) = [P(L_{t-1}) * (1 - P(S))] / [P(L_{t-1}) * (1 - P(S)) + (1 - P(L_{t-1})) * P(G)]
 *
 *   If O_t = 0 (incorrect):
 *     P(L_{t-1} | O_t = 0) = [P(L_{t-1}) * P(S)] / [P(L_{t-1}) * P(S) + (1 - P(L_{t-1})) * (1 - P(G))]
 *
 *   Transition to step t:
 *     P(L_t) = P(L_{t-1} | O_t) + (1 - P(L_{t-1} | O_t)) * P(T)
 *
 * Note: Initial BKT parameters (P(L0), P(T), P(G), P(S)) are configured prior assumptions
 * (parameterSource = "CONFIGURED_PRIOR"), NOT empirically learned via EM/gradient fitting.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BayesianKnowledgeTracingService {

    public static final String PARAMETER_SOURCE_PRIOR = "CONFIGURED_PRIOR";
    private static final double MIN_PROB = 0.001;
    private static final double MAX_PROB = 0.999;

    private final StudentKnowledgeStateRepository stateRepo;

    @Value("${bkt.p-init:0.25}")
    private double pInit = 0.25;

    @Value("${bkt.p-learn:0.15}")
    private double pLearn = 0.15;

    @Value("${bkt.p-guess:0.20}")
    private double pGuess = 0.20;

    @Value("${bkt.p-slip:0.10}")
    private double pSlip = 0.10;

    @Value("${bkt.mastery-threshold:0.80}")
    private double masteryThreshold = 0.80;

    @Value("${bkt.developing-threshold:0.45}")
    private double developingThreshold = 0.45;

    public static String topicKeyForLesson(Long lessonId) {
        return "LESSON:" + lessonId;
    }

    /**
     * Pure BKT single-observation update equation (directly unit-testable).
     */
    public double updateMastery(double priorMastery, boolean correct, double learn, double guess, double slip) {
        double pL = clamp(priorMastery);
        double pT = clamp(learn);
        double pG = clamp(guess);
        double pS = clamp(slip);

        double posterior;
        if (correct) {
            double num = pL * (1.0 - pS);
            double den = num + (1.0 - pL) * pG;
            posterior = den > 0.0 ? num / den : pL;
        } else {
            double num = pL * pS;
            double den = num + (1.0 - pL) * (1.0 - pG);
            posterior = den > 0.0 ? num / den : pL;
        }

        double updated = posterior + (1.0 - posterior) * pT;
        return clamp(updated);
    }

    public double updateMastery(double priorMastery, boolean correct) {
        return updateMastery(priorMastery, correct, pLearn, pGuess, pSlip);
    }

    /**
     * Applies sequential per-question BKT updates for a verified attempt.
     * Idempotent: refuses to double-update if {@code attemptId} matches {@code state.lastAttemptId}.
     */
    @Transactional
    public StudentKnowledgeState recordAttemptObservations(Student student,
                                                           Lesson lesson,
                                                           String attemptId,
                                                           List<Boolean> questionOutcomes) {
        if (student == null || lesson == null || lesson.getLessonId() == null
                || questionOutcomes == null || questionOutcomes.isEmpty()) {
            return null;
        }

        String topicKey = topicKeyForLesson(lesson.getLessonId());
        StudentKnowledgeState state = stateRepo
                .findByStudent_StudentIdAndTopicKey(student.getStudentId(), topicKey)
                .orElseGet(() -> StudentKnowledgeState.builder()
                        .student(student)
                        .lesson(lesson)
                        .topicKey(topicKey)
                        .subject(lesson.getCourse() != null ? lesson.getCourse().getTitle() : "General")
                        .masteryProbability(clamp(pInit))
                        .pInit(clamp(pInit))
                        .pLearn(clamp(pLearn))
                        .pGuess(clamp(pGuess))
                        .pSlip(clamp(pSlip))
                        .observationCount(0)
                        .correctCount(0)
                        .parameterSource(PARAMETER_SOURCE_PRIOR)
                        .updatedAt(LocalDateTime.now())
                        .build());

        // Idempotency guard: never apply the same attempt twice (e.g. offline sync retries)
        if (attemptId != null && !attemptId.isBlank() && attemptId.equals(state.getLastAttemptId())) {
            log.debug("Skipping duplicate BKT mastery update for attemptId={} topic={}", attemptId, topicKey);
            return state;
        }

        double currentMastery = state.getMasteryProbability() != null ? state.getMasteryProbability() : clamp(pInit);
        int obs = state.getObservationCount() != null ? state.getObservationCount() : 0;
        int corr = state.getCorrectCount() != null ? state.getCorrectCount() : 0;

        for (Boolean isCorrect : questionOutcomes) {
            boolean outcome = Boolean.TRUE.equals(isCorrect);
            currentMastery = updateMastery(currentMastery, outcome,
                    state.getPLearn() != null ? state.getPLearn() : pLearn,
                    state.getPGuess() != null ? state.getPGuess() : pGuess,
                    state.getPSlip() != null ? state.getPSlip() : pSlip);
            obs++;
            if (outcome) corr++;
        }

        state.setMasteryProbability(round4(currentMastery));
        state.setObservationCount(obs);
        state.setCorrectCount(corr);
        state.setLastAttemptId(attemptId);
        state.setUpdatedAt(LocalDateTime.now());
        if (state.getLesson() == null) state.setLesson(lesson);
        if (state.getSubject() == null && lesson.getCourse() != null) {
            state.setSubject(lesson.getCourse().getTitle());
        }
        return stateRepo.save(state);
    }

    @Transactional(readOnly = true)
    public StudentKnowledgeState getOrDefaultState(Student student, Lesson lesson) {
        String topicKey = topicKeyForLesson(lesson.getLessonId());
        return stateRepo.findByStudent_StudentIdAndTopicKey(student.getStudentId(), topicKey)
                .orElseGet(() -> StudentKnowledgeState.builder()
                        .student(student)
                        .lesson(lesson)
                        .topicKey(topicKey)
                        .subject(lesson.getCourse() != null ? lesson.getCourse().getTitle() : "General")
                        .masteryProbability(clamp(pInit))
                        .pInit(clamp(pInit))
                        .pLearn(clamp(pLearn))
                        .pGuess(clamp(pGuess))
                        .pSlip(clamp(pSlip))
                        .observationCount(0)
                        .correctCount(0)
                        .parameterSource(PARAMETER_SOURCE_PRIOR)
                        .updatedAt(LocalDateTime.now())
                        .build());
    }

    @Transactional(readOnly = true)
    public List<StudentKnowledgeState> getStudentStates(Long studentId) {
        return stateRepo.findByStudent_StudentIdOrderByUpdatedAtDesc(studentId);
    }

    public String selectDifficulty(double masteryProbability, int observationCount) {
        if (observationCount == 0) return "EASY";
        if (masteryProbability >= masteryThreshold) return "HARD";
        if (masteryProbability < developingThreshold) return "EASY";
        return "MEDIUM";
    }

    public String selectAction(double masteryProbability, int observationCount) {
        if (observationCount == 0) return "START_FOUNDATION";
        if (masteryProbability >= masteryThreshold) return "ADVANCE_CHALLENGE";
        if (masteryProbability < developingThreshold) return "PRACTICE_EASIER";
        return "MAINTAIN_AND_REVISE";
    }

    public double getPInit() { return pInit; }
    public double getPLearn() { return pLearn; }
    public double getPGuess() { return pGuess; }
    public double getPSlip() { return pSlip; }
    public double getMasteryThreshold() { return masteryThreshold; }
    public double getDevelopingThreshold() { return developingThreshold; }

    private double clamp(double v) {
        return Math.max(MIN_PROB, Math.min(MAX_PROB, v));
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
