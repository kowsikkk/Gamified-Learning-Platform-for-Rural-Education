package org.gamifiedplatform.ai.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.AIChatRequestDto;
import org.gamifiedplatform.dto.AIChatResponseDto;
import org.gamifiedplatform.entity.AIChatHistory;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.AIChatHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final DoubtAssistantService doubtAssistantService;
    private final AIChatHistoryRepository chatHistoryRepo;

    @Transactional
    public AIChatResponseDto askAI(Student student, AIChatRequestDto req) {
        return doubtAssistantService.askDoubt(student, req);
    }

    public List<AIChatHistory> getChatHistoryForLesson(Long studentId, Long lessonId) {
        return chatHistoryRepo.findByStudent_StudentIdAndLesson_LessonIdOrderByCreatedAtAsc(studentId, lessonId);
    }

    public List<AIChatHistory> getStudentChatHistory(Long studentId) {
        return chatHistoryRepo.findByStudent_StudentIdOrderByCreatedAtDesc(studentId);
    }
}
