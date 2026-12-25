package org.gamifiedplatform.ai.service;

import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.ai.engine.QuestionGenerator;
import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.impl.RuleBasedEducationalAIProvider;
import org.gamifiedplatform.dto.GeneratedQuestionDto;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.gamifiedplatform.dto.QuizApprovalRequest;
import org.gamifiedplatform.dto.QuizRequest;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.QuizRepository;
import org.gamifiedplatform.service.QuizService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Generates lesson-grounded quiz questions via Gemini/fallback, enforces strict JSON & schema validation,
 * and persists approved questions only upon explicit teacher approval.
 */
@Slf4j
@Service
public class QuizGenerationService {

    private final QuestionGenerator questionGenerator;
    private final PromptBuilder promptBuilder;
    private final ResponseParser responseParser;
    private final RuleBasedEducationalAIProvider fallbackProvider;
    private final LessonRepository lessonRepo;
    private final QuizRepository quizRepo;
    private final QuizService quizService;

    public QuizGenerationService(QuestionGenerator questionGenerator,
                                 PromptBuilder promptBuilder,
                                 ResponseParser responseParser,
                                 RuleBasedEducationalAIProvider fallbackProvider,
                                 LessonRepository lessonRepo,
                                 QuizRepository quizRepo,
                                 QuizService quizService) {
        this.questionGenerator = questionGenerator;
        this.promptBuilder = promptBuilder;
        this.responseParser = responseParser;
        this.fallbackProvider = fallbackProvider;
        this.lessonRepo = lessonRepo;
        this.quizRepo = quizRepo;
        this.quizService = quizService;
    }

    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto req) {
        if (req == null) {
            throw new IllegalArgumentException("Question generation request is required");
        }

        Lesson lesson = null;
        Set<String> existingQuestions = Set.of();

        if (req.getLessonId() != null) {
            lesson = lessonRepo.findById(req.getLessonId())
                    .orElseThrow(() -> new IllegalArgumentException("Lesson not found: " + req.getLessonId()));
            if (req.getTopic() == null || req.getTopic().trim().isEmpty()) {
                req.setTopic(lesson.getTitle());
            }
            if ((req.getSubject() == null || req.getSubject().trim().isEmpty()) && lesson.getCourse() != null) {
                req.setSubject(lesson.getCourse().getTitle());
            }
            if ((req.getStudentClass() == null || req.getStudentClass().trim().isEmpty())
                    && lesson.getCourse() != null && lesson.getCourse().getGrade() != null) {
                req.setStudentClass(String.valueOf(lesson.getCourse().getGrade()));
            }
            existingQuestions = quizRepo.findByLesson_LessonId(lesson.getLessonId()).stream()
                    .map(Quiz::getQuestion)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        }

        if (req.getTopic() == null || req.getTopic().trim().isEmpty()) {
            throw new IllegalArgumentException("Please provide a topic or select a lesson");
        }

        int count = req.getNumberOfQuestions() != null ? Math.min(Math.max(1, req.getNumberOfQuestions()), 10) : 5;
        req.setNumberOfQuestions(count);

        String groundedPrompt = promptBuilder.buildGroundedQuestionGenerationPrompt(req, lesson);
        List<GeneratedQuestionDto> generated = questionGenerator.generateWithPrompt(req, groundedPrompt);

        List<GeneratedQuestionDto> validated = responseParser.validateAndNormalizeQuestions(
                generated, req, existingQuestions
        );

        if (validated.isEmpty()) {
            log.warn("AI question generation produced no valid questions after JSON Schema validation; using fallback provider {}.",
                    fallbackProvider.getProviderName());
            List<GeneratedQuestionDto> fallbackRaw = fallbackProvider.generateQuestions(req, groundedPrompt);
            for (GeneratedQuestionDto q : fallbackRaw) {
                q.setProvider(fallbackProvider.getProviderName());
                q.setFallbackUsed(true);
                q.setFallbackReason("Primary AI output failed schema validation or was empty.");
                q.setSchemaValidated(false);
            }
            validated = responseParser.validateAndNormalizeQuestions(fallbackRaw, req, existingQuestions);
            // If all fallback questions already existed in DB for this lesson, validate without DB dedup as last resort
            if (validated.isEmpty()) {
                validated = responseParser.validateAndNormalizeQuestions(fallbackRaw, req, Set.of());
            }
        }

        return validated;
    }

    @Transactional
    public List<Quiz> approveAndSaveQuestions(QuizApprovalRequest req) {
        if (req == null || req.getLessonId() == null) {
            throw new IllegalArgumentException("Lesson ID is required to save approved questions");
        }
        if (req.getQuestions() == null || req.getQuestions().isEmpty()) {
            throw new IllegalArgumentException("At least one approved question is required");
        }

        lessonRepo.findById(req.getLessonId())
                .orElseThrow(() -> new IllegalArgumentException("Lesson not found: " + req.getLessonId()));

        Set<String> seenQuestions = quizRepo.findByLesson_LessonId(req.getLessonId()).stream()
                .map(Quiz::getQuestion)
                .filter(Objects::nonNull)
                .map(q -> q.toLowerCase(Locale.ROOT).trim())
                .collect(Collectors.toCollection(HashSet::new));

        List<Quiz> saved = new ArrayList<>();
        for (QuizRequest qReq : req.getQuestions()) {
            if (qReq == null || qReq.getQuestion() == null || qReq.getQuestion().trim().isEmpty()) {
                throw new IllegalArgumentException("Every approved question must have non-empty question text");
            }
            String norm = qReq.getQuestion().toLowerCase(Locale.ROOT).trim();
            if (!seenQuestions.add(norm)) {
                throw new IllegalArgumentException("Duplicate question detected: " + qReq.getQuestion().trim());
            }
            qReq.setLessonId(req.getLessonId());
            saved.add(quizService.create(qReq));
        }
        return saved;
    }
}
