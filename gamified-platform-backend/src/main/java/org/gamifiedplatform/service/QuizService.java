package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.QuizRequest;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.QuizRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuizService {

    private final QuizRepository quizRepo;
    private final LessonRepository lessonRepo;

    public Quiz create(QuizRequest req) {
        Lesson lesson = lessonRepo.findById(req.getLessonId())
                .orElseThrow(() -> new RuntimeException("Lesson not found: " + req.getLessonId()));
        Quiz quiz = Quiz.builder()
                .question(req.getQuestion())
                .option1(req.getOption1())
                .option2(req.getOption2())
                .option3(req.getOption3())
                .option4(req.getOption4())
                .correctAnswer(req.getCorrectAnswer())
                .xpReward(req.getXpReward() != null ? req.getXpReward() : 10)
                .lesson(lesson)
                .build();
        return quizRepo.save(quiz);
    }

    public List<Quiz> getByLesson(Long lessonId) {
        return quizRepo.findByLesson_LessonId(lessonId);
    }

    public List<Quiz> getAll() { return quizRepo.findAll(); }
    public void delete(Long id) { quizRepo.deleteById(id); }
}
