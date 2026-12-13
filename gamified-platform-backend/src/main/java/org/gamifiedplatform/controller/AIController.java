package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.AIChatHistory;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.AIService;
import org.gamifiedplatform.service.StudentAccessService;
import org.gamifiedplatform.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AIController {

    private final AIService aiService;
    private final StudentService studentService;
    private final StudentAccessService studentAccessService;

    // Feature 1: AI Doubt Assistant Chat
    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<AIChatResponseDto>> chat(Authentication auth,
                                                               @RequestBody AIChatRequestDto request) {
        if (auth == null || auth.getName() == null) {
            throw new AccessDeniedException("Authentication required to use AI Doubt Assistant");
        }
        Student student = null;
        try {
            student = studentService.getProfile(auth.getName());
        } catch (Exception ignored) {}
        AIChatResponseDto response = aiService.askAI(student, request);
        return ResponseEntity.ok(ApiResponse.ok("AI response generated", response));
    }

    // Feature 1: Get Lesson Chat History
    @GetMapping("/chat/history/{lessonId}")
    public ResponseEntity<ApiResponse<List<AIChatHistory>>> getLessonChatHistory(Authentication auth,
                                                                                 @PathVariable Long lessonId) {
        if (auth == null || auth.getName() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        Student student = studentService.getProfile(auth.getName());
        List<AIChatHistory> history = aiService.getChatHistory(student.getStudentId(), lessonId);
        return ResponseEntity.ok(ApiResponse.ok("Chat history fetched", history));
    }

    // Feature 1: Get Student Chat History for Parents/Teachers (or own student)
    @GetMapping("/chat/history/student/{studentId}")
    public ResponseEntity<ApiResponse<List<AIChatHistory>>> getStudentChatHistory(Authentication auth,
                                                                                  @PathVariable Long studentId) {
        studentAccessService.assertCanAccessStudent(auth, studentId);
        List<AIChatHistory> history = aiService.getStudentChatHistory(studentId);
        return ResponseEntity.ok(ApiResponse.ok("Student AI chat history fetched", history));
    }

    // Feature 3: AI Quiz Question Generator (For Teachers & Admins)
    @PostMapping("/question-generator")
    public ResponseEntity<ApiResponse<List<GeneratedQuestionDto>>> generateQuestions(@RequestBody QuestionGenerateRequestDto request) {
        List<GeneratedQuestionDto> questions = aiService.generateQuestions(request);
        return ResponseEntity.ok(ApiResponse.ok("Questions generated successfully", questions));
    }

    // Feature 3: Explicit Teacher Approval & Save for AI-Generated Questions
    @PostMapping("/question-generator/approve")
    public ResponseEntity<ApiResponse<List<Quiz>>> approveGeneratedQuestions(@Valid @RequestBody QuizApprovalRequest request) {
        List<Quiz> saved = aiService.approveGeneratedQuestions(request);
        return ResponseEntity.ok(ApiResponse.ok("Approved questions saved successfully", saved));
    }

    // Feature 4: AI Story Mode (Convert Lesson into Story)
    @PostMapping("/story")
    public ResponseEntity<ApiResponse<StoryResponseDto>> generateStory(@RequestBody StoryRequestDto request) {
        StoryResponseDto story = aiService.generateStory(request);
        return ResponseEntity.ok(ApiResponse.ok("Story generated successfully", story));
    }
}
