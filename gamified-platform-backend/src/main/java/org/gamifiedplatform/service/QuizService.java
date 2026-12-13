package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.QuizRequest;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.QuizRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class QuizService {

    private final QuizRepository quizRepo;
    private final LessonRepository lessonRepo;

    public Quiz create(QuizRequest req) {
        Lesson lesson = lessonRepo.findById(req.getLessonId())
                .orElseThrow(() -> new RuntimeException("Lesson not found: " + req.getLessonId()));

        String resolvedAnswer = validateAndResolveCorrectAnswer(req);

        Quiz quiz = Quiz.builder()
                .question(req.getQuestion().trim())
                .option1(req.getOption1() != null ? req.getOption1().trim() : "")
                .option2(req.getOption2() != null ? req.getOption2().trim() : "")
                .option3(req.getOption3() != null ? req.getOption3().trim() : "")
                .option4(req.getOption4() != null ? req.getOption4().trim() : "")
                .correctAnswer(resolvedAnswer)
                .xpReward(req.getXpReward() != null ? req.getXpReward() : 10)
                .lesson(lesson)
                .build();
        return quizRepo.save(quiz);
    }

    private String validateAndResolveCorrectAnswer(QuizRequest req) {
        if (req.getQuestion() == null || req.getQuestion().trim().isEmpty()) {
            throw new IllegalArgumentException("Question text must not be empty");
        }
        if (req.getCorrectAnswer() == null || req.getCorrectAnswer().trim().isEmpty()) {
            throw new IllegalArgumentException("Correct answer must not be empty");
        }

        List<String> nonBlankOptions = List.of(
                        req.getOption1() != null ? req.getOption1().trim() : "",
                        req.getOption2() != null ? req.getOption2().trim() : "",
                        req.getOption3() != null ? req.getOption3().trim() : "",
                        req.getOption4() != null ? req.getOption4().trim() : ""
                ).stream()
                .filter(opt -> !opt.isEmpty())
                .toList();

        String ans = req.getCorrectAnswer().trim();
        if (nonBlankOptions.size() >= 2) {
            return nonBlankOptions.stream()
                    .filter(opt -> Objects.equals(opt.toLowerCase(), ans.toLowerCase()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Correct answer must match one of the provided options"));
        }
        return ans;
    }

    public List<Quiz> getByLesson(Long lessonId) {
        return quizRepo.findByLesson_LessonId(lessonId);
    }

    public List<Quiz> getAll() { return quizRepo.findAll(); }
    public void delete(Long id) { quizRepo.deleteById(id); }
}
