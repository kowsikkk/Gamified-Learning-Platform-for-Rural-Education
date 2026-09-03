package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.ai.engine.QuestionGenerator;
import org.gamifiedplatform.ai.engine.StoryGenerator;
import org.gamifiedplatform.ai.service.ChatService;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.AIChatHistory;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.LessonRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AIService {

    private final ChatService chatService;
    private final QuestionGenerator questionGenerator;
    private final StoryGenerator storyGenerator;
    private final LessonRepository lessonRepo;

    public AIChatResponseDto askAI(Student student, AIChatRequestDto req) {
        return chatService.askAI(student, req);
    }

    public List<AIChatHistory> getChatHistory(Long studentId, Long lessonId) {
        return chatService.getChatHistoryForLesson(studentId, lessonId);
    }

    public List<AIChatHistory> getStudentChatHistory(Long studentId) {
        return chatService.getStudentChatHistory(studentId);
    }

    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto req) {
        if (req.getLessonId() != null && (req.getTopic() == null || req.getTopic().isEmpty())) {
            Lesson lesson = lessonRepo.findById(req.getLessonId()).orElse(null);
            if (lesson != null) {
                req.setTopic(lesson.getTitle());
                if (req.getSubject() == null && lesson.getCourse() != null) {
                    req.setSubject(lesson.getCourse().getTitle());
                }
            }
        }
        return questionGenerator.generate(req);
    }

    public StoryResponseDto generateStory(StoryRequestDto req) {
        if (req.getLessonId() != null && (req.getTopic() == null || req.getTopic().isEmpty())) {
            Lesson lesson = lessonRepo.findById(req.getLessonId()).orElse(null);
            if (lesson != null) {
                req.setTopic(lesson.getTitle());
            }
        }
        return storyGenerator.generate(req);
    }
}
