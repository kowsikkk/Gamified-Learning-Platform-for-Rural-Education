package org.gamifiedplatform.ai.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.AIChatRequestDto;
import org.gamifiedplatform.dto.AIChatResponseDto;
import org.gamifiedplatform.entity.AIChatHistory;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.AIChatHistoryRepository;
import org.gamifiedplatform.repository.LessonRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ChatService {

    private final AIProvider aiProvider;
    private final PromptBuilder promptBuilder;
    private final AIChatHistoryRepository chatHistoryRepo;
    private final LessonRepository lessonRepo;

    public ChatService(@Qualifier("geminiAIProvider") AIProvider aiProvider,
                       PromptBuilder promptBuilder,
                       AIChatHistoryRepository chatHistoryRepo,
                       LessonRepository lessonRepo) {
        this.aiProvider = aiProvider;
        this.promptBuilder = promptBuilder;
        this.chatHistoryRepo = chatHistoryRepo;
        this.lessonRepo = lessonRepo;
    }

    @Transactional
    public AIChatResponseDto askAI(Student student, AIChatRequestDto req) {
        Lesson lesson = null;
        if (req.getLessonId() != null) {
            lesson = lessonRepo.findById(req.getLessonId()).orElse(null);
            if (lesson != null) {
                if (req.getSubject() == null && lesson.getCourse() != null) {
                    req.setSubject(lesson.getCourse().getTitle());
                }
                if (req.getChapter() == null) {
                    req.setChapter(lesson.getTitle());
                }
            }
        }
        if (req.getStudentClass() == null && student != null) {
            req.setStudentClass(student.getStudentClass());
        }

        String prompt = promptBuilder.buildChatPrompt(req);
        AIChatResponseDto response = aiProvider.generateChatAnswer(req, prompt);

        // Persist to AIChatHistory
        if (student != null) {
            AIChatHistory history = AIChatHistory.builder()
                    .student(student)
                    .lesson(lesson)
                    .question(req.getQuestion())
                    .answer(response.getAnswer())
                    .subject(req.getSubject())
                    .chapter(req.getChapter())
                    .studentClass(req.getStudentClass())
                    .createdAt(LocalDateTime.now())
                    .build();
            chatHistoryRepo.save(history);
        }

        return response;
    }

    public List<AIChatHistory> getChatHistoryForLesson(Long studentId, Long lessonId) {
        return chatHistoryRepo.findByStudent_StudentIdAndLesson_LessonIdOrderByCreatedAtAsc(studentId, lessonId);
    }

    public List<AIChatHistory> getStudentChatHistory(Long studentId) {
        return chatHistoryRepo.findByStudent_StudentIdOrderByCreatedAtDesc(studentId);
    }
}
