package org.gamifiedplatform.ai.engine;

import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.CourseRepository;
import org.gamifiedplatform.repository.GameHistoryRepository;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.ProgressRepository;
import org.gamifiedplatform.service.StudentPerformanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationModuleTest {

    private List<Course> courses;
    private List<Lesson> lessons;
    private List<Progress> progressList;
    private List<GameHistory> gameHistories;
    private RecommendationEngine engine;
    private Student student;

    @BeforeEach
    void setUp() {
        courses = new ArrayList<>();
        lessons = new ArrayList<>();
        progressList = new ArrayList<>();
        gameHistories = new ArrayList<>();

        student = Student.builder()
                .studentId(10L)
                .name("Kavitha")
                .email("kavitha@edu.in")
                .studentClass("5")
                .build();

        Course science = Course.builder().courseId(1L).title("Science").grade(5).build();
        Course math = Course.builder().courseId(2L).title("Mathematics").grade(5).build();

        Lesson l1 = Lesson.builder().lessonId(101L).title("Photosynthesis").course(science).gameType(GameType.BALLOON_POP).build();
        Lesson l2 = Lesson.builder().lessonId(102L).title("Water Cycle").course(science).gameType(GameType.TREASURE_HUNT).build();
        Lesson l3 = Lesson.builder().lessonId(103L).title("Fractions").course(math).gameType(GameType.WORD_BUILDER).build();
        Lesson l4 = Lesson.builder().lessonId(104L).title("Decimals").course(math).gameType(GameType.MEMORY_MATCH).build();

        science.setLessons(List.of(l1, l2));
        math.setLessons(List.of(l3, l4));

        courses.addAll(List.of(science, math));
        lessons.addAll(List.of(l1, l2, l3, l4));

        ProgressRepository progressRepo = proxy(ProgressRepository.class, (m, a) -> switch (m) {
            case "findByStudent_StudentId" -> progressList;
            default -> null;
        });
        GameHistoryRepository gameRepo = proxy(GameHistoryRepository.class, (m, a) -> switch (m) {
            case "findByStudent_StudentIdOrderByPlayedAtDesc" -> gameHistories;
            default -> null;
        });
        CourseRepository courseRepo = proxy(CourseRepository.class, (m, a) -> switch (m) {
            case "findAll" -> courses;
            default -> null;
        });
        LessonRepository lessonRepo = proxy(LessonRepository.class, (m, a) -> switch (m) {
            case "findAll" -> lessons;
            default -> null;
        });

        StudentPerformanceService perfService = new StudentPerformanceService(progressRepo, gameRepo, courseRepo);
        engine = new RecommendationEngine(perfService, lessonRepo);
    }

    @Test
    void weakChapterIdentification_RanksPracticeAgainWithRealScoreExplanation() {
        Lesson photo = lessons.get(0);
        progressList.add(Progress.builder()
                .student(student).lesson(photo).status("COMPLETED")
                .score(45).bestScore(45).completedAt(LocalDateTime.now().minusDays(1)).build());

        List<LearningRecommendation> recs = engine.computeRecommendations(student);

        assertFalse(recs.isEmpty());
        LearningRecommendation practice = recs.stream()
                .filter(r -> "PRACTICE_AGAIN".equals(r.getRecommendationType()))
                .findFirst().orElseThrow();

        assertEquals(101L, practice.getLesson().getLessonId());
        assertTrue(practice.getReason().contains("45%"));
        assertTrue(practice.getScore() > 0 && practice.getScore() <= 100);
        assertEquals("SERVER", practice.getSource());
    }

    @Test
    void highPerformingStudent_DoesNotRepeatedlyRecommendMasteredLessons() {
        for (Lesson l : lessons) {
            progressList.add(Progress.builder()
                    .student(student).lesson(l).status("COMPLETED")
                    .score(95).bestScore(95).completedAt(LocalDateTime.now().minusDays(5)).build());
        }

        List<LearningRecommendation> recs = engine.computeRecommendations(student);

        assertTrue(recs.stream().noneMatch(r -> "PRACTICE_AGAIN".equals(r.getRecommendationType())));
        assertTrue(recs.stream().noneMatch(r -> "REVISION_LESSON".equals(r.getRecommendationType())));
    }

    @Test
    void incompleteLessons_ProducesNextLessonAndPreventsDuplicates() {
        // Complete l1 with good score; l2, l3, l4 are incomplete
        progressList.add(Progress.builder()
                .student(student).lesson(lessons.get(0)).status("COMPLETED")
                .score(88).bestScore(88).completedAt(LocalDateTime.now()).build());

        List<LearningRecommendation> recs = engine.computeRecommendations(student);

        assertTrue(recs.stream().anyMatch(r -> "NEXT_LESSON".equals(r.getRecommendationType())));
        // Ensure no duplicate lessonIds across recommendations
        List<Long> lessonIds = recs.stream()
                .map(r -> r.getLesson() != null ? r.getLesson().getLessonId() : null)
                .filter(Objects::nonNull)
                .toList();
        assertEquals(new HashSet<>(lessonIds).size(), lessonIds.size());
        // Verify sorted descending by score
        for (int i = 0; i < recs.size() - 1; i++) {
            assertTrue(recs.get(i).getScore() >= recs.get(i + 1).getScore());
        }
    }

    @Test
    void revisionLesson_GeneratedForOlderNonMasteredCompletion() {
        progressList.add(Progress.builder()
                .student(student).lesson(lessons.get(0)).status("COMPLETED")
                .score(75).bestScore(75).completedAt(LocalDateTime.now().minusDays(4)).build());

        List<LearningRecommendation> recs = engine.computeRecommendations(student);

        Optional<LearningRecommendation> rev = recs.stream()
                .filter(r -> "REVISION_LESSON".equals(r.getRecommendationType()))
                .findFirst();
        assertTrue(rev.isPresent());
        assertTrue(rev.get().getReason().contains("4 days"));
        assertTrue(rev.get().getReason().contains("75%"));
    }

    @Test
    void missingStudentData_HandlesEmptyCoursesAndProgressSafely() {
        courses.clear();
        lessons.clear();
        List<LearningRecommendation> recs = engine.computeRecommendations(student);
        assertNotNull(recs);
        assertTrue(recs.isEmpty());
    }

    @FunctionalInterface
    private interface RepoInvocation {
        Object invoke(String method, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, RepoInvocation handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (p, m, a) -> handler.invoke(m.getName(), a)
        );
    }
}
