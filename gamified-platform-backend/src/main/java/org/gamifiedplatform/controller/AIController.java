package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.AIChatHistory;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.*;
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
    private final LessonService lessonService;
    private final CourseService courseService;
    private final org.gamifiedplatform.ai.provider.impl.GeminiAIProvider geminiAIProvider;
    private final org.gamifiedplatform.ai.embedding.GeminiEmbeddingProvider geminiEmbeddingProvider;

    // Safe AI configuration status endpoint (never exposes any API keys)
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getAiStatus() {
        java.util.Map<String, Object> status = new java.util.LinkedHashMap<>();
        status.put("externalEnabled", geminiAIProvider.isExternalEnabled());
        status.put("geminiConfigured", geminiAIProvider.isAvailable());
        status.put("model", geminiAIProvider.getConfiguredModel());
        status.put("embeddingModelConfigured", geminiEmbeddingProvider.isAvailable());
        status.put("embeddingModel", geminiEmbeddingProvider.getConfiguredEmbeddingModel());
        status.put("retrievalMode", geminiEmbeddingProvider.isAvailable() ? "SEMANTIC_EMBEDDING" : "LOCAL_TFIDF_LEXICAL");
        status.put("fallbackProvider", "RuleBasedEducationalAI");
        return ResponseEntity.ok(ApiResponse.ok("AI status fetched", status));
    }

    // Feature 1: AI Doubt Assistant Chat
    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<AIChatResponseDto>> chat(Authentication auth,
                                                               @RequestBody AIChatRequestDto request) {
        if (auth == null || auth.getName() == null) {
            throw new AccessDeniedException("Authentication required to use AI Doubt Assistant");
        }
        Student student = null;
        if (studentAccessService.hasRole(auth, "ROLE_STUDENT")) {
            student = studentService.getProfile(auth.getName());
        }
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

    // Feature 3: AI Quiz Question Generator (For Teachers & Admins; enforces lesson ownership)
    @PostMapping("/question-generator")
    public ResponseEntity<ApiResponse<List<GeneratedQuestionDto>>> generateQuestions(
            Authentication auth,
            @RequestBody QuestionGenerateRequestDto request) {
        if (request != null && request.getLessonId() != null) {
            Lesson lesson = lessonService.getById(request.getLessonId());
            if (lesson.getCourse() != null) {
                courseService.assertCanManageCourse(auth, lesson.getCourse());
            }
        }
        List<GeneratedQuestionDto> questions = aiService.generateQuestions(request);
        return ResponseEntity.ok(ApiResponse.ok("Questions generated successfully", questions));
    }

    // Feature 3: Explicit Teacher Approval & Save for AI-Generated Questions
    @PostMapping("/question-generator/approve")
    public ResponseEntity<ApiResponse<List<Quiz>>> approveGeneratedQuestions(
            Authentication auth,
            @Valid @RequestBody QuizApprovalRequest request) {
        if (request.getLessonId() != null) {
            Lesson lesson = lessonService.getById(request.getLessonId());
            if (lesson.getCourse() != null) {
                courseService.assertCanManageCourse(auth, lesson.getCourse());
            }
        }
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
