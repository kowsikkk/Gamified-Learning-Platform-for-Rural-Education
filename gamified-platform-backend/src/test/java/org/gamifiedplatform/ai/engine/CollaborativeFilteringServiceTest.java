package org.gamifiedplatform.ai.engine;

import org.gamifiedplatform.entity.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests using clearly labeled SYNTHETIC interaction datasets to verify
 * user-based collaborative filtering, cosine similarity, cold-start fallback, and eligibility filtering.
 */
class CollaborativeFilteringServiceTest {

    private final CollaborativeFilteringService cfService = new CollaborativeFilteringService(null, null);

    @Test
    void syntheticDataset_PredictsRelevantUnfinishedEligibleLesson() {
        Student target = Student.builder().studentId(1L).name("Target").build();
        Student peerSimilar = Student.builder().studentId(2L).name("PeerA").build();
        Student peerDifferent = Student.builder().studentId(3L).name("PeerB").build();

        Lesson l1 = Lesson.builder().lessonId(101L).title("Fractions").build();
        Lesson l2 = Lesson.builder().lessonId(102L).title("Decimals").build();
        Lesson l3 = Lesson.builder().lessonId(103L).title("Geometry").build();
        Lesson l4Ineligible = Lesson.builder().lessonId(104L).title("Grade 8 Algebra").build();

        List<Progress> progress = List.of(
                // Target completed Fractions (90%)
                Progress.builder().student(target).lesson(l1).status("COMPLETED").bestScore(90).build(),
                // Similar peer completed Fractions (92%), Decimals (88%), and Grade 8 Algebra (95%)
                Progress.builder().student(peerSimilar).lesson(l1).status("COMPLETED").bestScore(92).build(),
                Progress.builder().student(peerSimilar).lesson(l2).status("COMPLETED").bestScore(88).build(),
                Progress.builder().student(peerSimilar).lesson(l4Ineligible).status("COMPLETED").bestScore(95).build(),
                // Different peer completed only Geometry (60%) — zero overlap with target
                Progress.builder().student(peerDifferent).lesson(l3).status("COMPLETED").bestScore(60).build()
        );

        Map<Long, CollaborativeFilteringService.CollaborativePrediction> preds =
                cfService.predictFromRecords(1L, Set.of(101L), Set.of(101L, 102L, 103L), progress, List.of());

        assertTrue(preds.containsKey(102L), "Should recommend Decimals completed by similar peer");
        assertFalse(preds.containsKey(101L), "Should not recommend already-completed Fractions");
        assertFalse(preds.containsKey(104L), "Should exclude ineligible Grade 8 lesson");
        assertFalse(preds.containsKey(103L), "Should ignore dissimilar peer with zero overlap");
        assertTrue(preds.get(102L).predictedRelevanceScore() > 70.0);
        assertEquals(1, preds.get(102L).supportingPeerCount());
    }

    @Test
    void coldStartStudent_ReturnsEmptyPredictions() {
        Student peer = Student.builder().studentId(2L).name("Peer").build();
        Lesson l1 = Lesson.builder().lessonId(101L).title("Plants").build();
        List<Progress> progress = List.of(
                Progress.builder().student(peer).lesson(l1).status("COMPLETED").bestScore(85).build()
        );

        var preds = cfService.predictFromRecords(999L, Set.of(), Set.of(101L), progress, List.of());
        assertTrue(preds.isEmpty());
    }
}
