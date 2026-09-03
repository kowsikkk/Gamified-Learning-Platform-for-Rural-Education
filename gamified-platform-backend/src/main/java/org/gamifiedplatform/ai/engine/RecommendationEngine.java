package org.gamifiedplatform.ai.engine;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RecommendationEngine {

    private final ProgressRepository progressRepo;
    private final CourseRepository courseRepo;
    private final LessonRepository lessonRepo;
    private final GameHistoryRepository gameHistoryRepo;

    public List<LearningRecommendation> computeRecommendations(Student student) {
        List<LearningRecommendation> list = new ArrayList<>();
        Long studentId = student.getStudentId();

        List<Progress> progressList = progressRepo.findByStudent_StudentId(studentId);
        List<Course> allCourses = courseRepo.findAll();
        List<GameHistory> gameHistories = gameHistoryRepo.findByStudent_StudentIdOrderByPlayedAtDesc(studentId);

        Set<Long> completedLessonIds = progressList.stream()
                .filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus()))
                .map(p -> p.getLesson().getLessonId())
                .collect(Collectors.toSet());

        // 1. Identify Weak Lessons / Lessons needing Practice (< 70% score) -> PRACTICE_AGAIN
        List<Progress> weakProgress = progressList.stream()
                .filter(p -> p.getScore() != null && p.getScore() < 70)
                .sorted(Comparator.comparingInt(Progress::getScore))
                .toList();

        for (Progress wp : weakProgress.stream().limit(2).toList()) {
            Lesson l = wp.getLesson();
            String gameName = l.getGameType() != null ? l.getGameType().name() : "BALLOON_POP";
            list.add(LearningRecommendation.builder()
                    .student(student)
                    .lesson(l)
                    .recommendationType("PRACTICE_AGAIN")
                    .title("Practice: " + l.getTitle())
                    .subject(l.getCourse() != null ? l.getCourse().getTitle() : "Subject Mastery")
                    .suggestedGame(gameName)
                    .priority(90)
                    .reason("You scored " + wp.getScore() + "% on " + l.getTitle() + ". Replay with " + formatGameName(gameName) + " to boost your accuracy and earn more coins!")
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        // 2. Identify Next Unlocked Lesson -> NEXT_LESSON
        boolean foundNext = false;
        for (Course course : allCourses) {
            List<Lesson> lessons = course.getLessons();
            if (lessons != null) {
                for (Lesson lesson : lessons) {
                    if (!completedLessonIds.contains(lesson.getLessonId())) {
                        list.add(LearningRecommendation.builder()
                                .student(student)
                                .lesson(lesson)
                                .recommendationType("NEXT_LESSON")
                                .title("Continue " + course.getTitle())
                                .subject(course.getTitle())
                                .suggestedGame(lesson.getGameType() != null ? lesson.getGameType().name() : "BALLOON_POP")
                                .priority(95)
                                .reason("Ready for your next challenge in " + course.getTitle() + "! Complete Lesson: " + lesson.getTitle() + " to level up.")
                                .createdAt(LocalDateTime.now())
                                .build());
                        foundNext = true;
                        break;
                    }
                }
            }
            if (foundNext) break;
        }

        // 3. Recommended Educational Game based on student play history -> SUGGESTED_GAME
        Map<GameType, Long> gameCounts = gameHistories.stream()
                .filter(gh -> gh.getGameType() != null)
                .collect(Collectors.groupingBy(GameHistory::getGameType, Collectors.counting()));

        // Suggest a game type student has played least or a popular interactive one
        GameType[] allGameTypes = GameType.values();
        GameType recommendedGame = allGameTypes[0];
        long minPlay = Long.MAX_VALUE;
        for (GameType gt : allGameTypes) {
            long count = gameCounts.getOrDefault(gt, 0L);
            if (count < minPlay) {
                minPlay = count;
                recommendedGame = gt;
            }
        }

        // Find any lesson matching that game type
        final GameType finalGame = recommendedGame;
        Optional<Lesson> suggestedGameLesson = lessonRepo.findAll().stream()
                .filter(l -> l.getGameType() == finalGame)
                .findFirst();

        if (suggestedGameLesson.isPresent()) {
            Lesson sgl = suggestedGameLesson.get();
            list.add(LearningRecommendation.builder()
                    .student(student)
                    .lesson(sgl)
                    .recommendationType("SUGGESTED_GAME")
                    .title("Play " + formatGameName(finalGame.name()))
                    .subject(sgl.getCourse() != null ? sgl.getCourse().getTitle() : "Game Challenge")
                    .suggestedGame(finalGame.name())
                    .priority(80)
                    .reason("Try the interactive " + formatGameName(finalGame.name()) + " game in " + sgl.getTitle() + " for a fun brain workout!")
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        // 4. Revision of completed lessons from 3+ days ago -> REVISION_LESSON
        for (Progress p : progressList) {
            if ("COMPLETED".equalsIgnoreCase(p.getStatus()) && p.getCompletedAt() != null &&
                    p.getCompletedAt().isBefore(LocalDateTime.now().minusDays(2))) {
                list.add(LearningRecommendation.builder()
                        .student(student)
                        .lesson(p.getLesson())
                        .recommendationType("REVISION_LESSON")
                        .title("Review: " + p.getLesson().getTitle())
                        .subject(p.getLesson().getCourse() != null ? p.getLesson().getCourse().getTitle() : "Revision")
                        .suggestedGame(p.getLesson().getGameType() != null ? p.getLesson().getGameType().name() : "BALLOON_POP")
                        .priority(75)
                        .reason("Spaced repetition: Quick 2-minute revision of " + p.getLesson().getTitle() + " to keep concepts crystal clear in your memory.")
                        .createdAt(LocalDateTime.now())
                        .build());
                break;
            }
        }

        // 5. If list is small, add default course exploration recommendation -> SUGGESTED_SUBJECT
        if (list.size() < 3 && !allCourses.isEmpty()) {
            Course c = allCourses.get(0);
            if (c.getLessons() != null && !c.getLessons().isEmpty()) {
                Lesson l = c.getLessons().get(0);
                list.add(LearningRecommendation.builder()
                        .student(student)
                        .lesson(l)
                        .recommendationType("SUGGESTED_SUBJECT")
                        .title("Explore " + c.getTitle())
                        .subject(c.getTitle())
                        .suggestedGame("BALLOON_POP")
                        .priority(70)
                        .reason("Start your journey into " + c.getTitle() + " with exciting animated games and real-world science stories.")
                        .createdAt(LocalDateTime.now())
                        .build());
            }
        }

        return list.stream()
                .sorted(Comparator.comparingInt(LearningRecommendation::getPriority).reversed())
                .limit(4)
                .toList();
    }

    private String formatGameName(String raw) {
        if (raw == null) return "Game";
        return Arrays.stream(raw.split("_"))
                .map(w -> w.substring(0, 1).toUpperCase() + w.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }
}
