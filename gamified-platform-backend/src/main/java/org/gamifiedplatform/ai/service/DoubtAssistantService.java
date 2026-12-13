package org.gamifiedplatform.ai.service;

import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.ai.service.RetrievalService.RetrievalResult;
import org.gamifiedplatform.ai.service.RetrievalService.ScoredPassage;
import org.gamifiedplatform.dto.AIChatRequestDto;
import org.gamifiedplatform.dto.AIChatResponseDto;
import org.gamifiedplatform.dto.RetrievedPassageDto;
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

/**
 * Orchestrates the RAG-based AI Doubt Assistant workflow:
 * lesson retrieval -> embedding & cosine similarity ranking -> grounded prompt -> Gemini / fallback.
 */
@Service
public class DoubtAssistantService {

    private final AIProvider aiProvider;
    private final PromptBuilder promptBuilder;
    private final RetrievalService retrievalService;
    private final AIChatHistoryRepository chatHistoryRepo;
    private final LessonRepository lessonRepo;

    public DoubtAssistantService(@Qualifier("geminiAIProvider") AIProvider aiProvider,
                                 PromptBuilder promptBuilder,
                                 RetrievalService retrievalService,
                                 AIChatHistoryRepository chatHistoryRepo,
                                 LessonRepository lessonRepo) {
        this.aiProvider = aiProvider;
        this.promptBuilder = promptBuilder;
        this.retrievalService = retrievalService;
        this.chatHistoryRepo = chatHistoryRepo;
        this.lessonRepo = lessonRepo;
    }

    @Transactional
    public AIChatResponseDto askDoubt(Student student, AIChatRequestDto req) {
        if (req.getQuestion() == null || req.getQuestion().trim().isEmpty()) {
            throw new IllegalArgumentException("Question must not be empty");
        }

        Lesson lesson = null;
        if (req.getLessonId() != null) {
            lesson = lessonRepo.findById(req.getLessonId()).orElse(null);
            if (lesson != null) {
                if ((req.getSubject() == null || req.getSubject().isBlank()) && lesson.getCourse() != null) {
                    req.setSubject(lesson.getCourse().getTitle());
                }
                if (req.getChapter() == null || req.getChapter().isBlank()) {
                    req.setChapter(lesson.getTitle());
                }
            }
        }
        if ((req.getStudentClass() == null || req.getStudentClass().isBlank()) && student != null) {
            req.setStudentClass(student.getStudentClass());
        }

        RetrievalResult retrieval = retrievalService.retrieveRelevantPassages(
                req.getLessonId(), req.getQuestion(), req.getStudentClass()
        );

        AIChatResponseDto response;
        if (!retrieval.contextFound()) {
            response = buildOutOfContextResponse(req, retrieval);
        } else {
            String groundedPrompt = promptBuilder.buildGroundedChatPrompt(req, retrieval);
            response = aiProvider.generateChatAnswer(req, groundedPrompt);
            response.setContextGrounded(true);
            response.setEmbeddingProvider(retrieval.embeddingProviderName());
            response.setMatchedPassages(toPassageDtos(retrieval.passages()));
        }

        if (student != null) {
            AIChatHistory history = AIChatHistory.builder()
                    .student(student)
                    .lesson(lesson)
                    .question(req.getQuestion().trim())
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

    private AIChatResponseDto buildOutOfContextResponse(AIChatRequestDto req, RetrievalResult retrieval) {
        boolean isTamil = "ta".equalsIgnoreCase(req.getLanguage());
        String lessonName = retrieval.primaryLessonTitle() != null
                ? retrieval.primaryLessonTitle()
                : (req.getChapter() != null ? req.getChapter() : "this lesson");

        String answer = isTamil
                ? String.format(
                "உங்கள் கேள்விக்கான தகவல் \"%s\" பாடத்தில் கண்டறியப்படவில்லை. இந்தப் பாடத்தின் தலைப்பு அல்லது கருத்துகள் தொடர்பான சந்தேகங்களைக் கேளுங்கள்!",
                lessonName)
                : String.format(
                "I could not find relevant information for your question in \"%s\". Please ask a question related to this lesson's topic or concepts!",
                lessonName);

        List<String> tips = isTamil
                ? List.of("பாடத்தின் தலைப்பு அல்லது வினாடி வினா கருத்துகளைப் பற்றிக் கேளுங்கள்.", "வேறு பாடத்திற்குச் சென்று அந்தப் பாடத்தின் AI உதவியாளரைப் பயன்படுத்தலாம்.")
                : List.of("Try asking about concepts mentioned in " + lessonName + ".", "Open the matching lesson if your question is about a different chapter.");

        return AIChatResponseDto.builder()
                .answer(answer)
                .relatedTips(tips)
                .studentClass(req.getStudentClass())
                .lessonId(req.getLessonId())
                .language(isTamil ? "ta" : "en")
                .provider("ContextGuard")
                .fallbackUsed(false)
                .contextGrounded(false)
                .embeddingProvider(retrieval.embeddingProviderName())
                .matchedPassages(List.of())
                .build();
    }

    private List<RetrievedPassageDto> toPassageDtos(List<ScoredPassage> passages) {
        return passages.stream()
                .map(p -> RetrievedPassageDto.builder()
                        .source(p.source())
                        .snippet(p.text())
                        .similarity(Math.round(p.similarity() * 1000.0) / 1000.0)
                        .build())
                .toList();
    }
}
