package org.gamifiedplatform.ai.service;

import org.gamifiedplatform.ai.engine.QuestionGenerator;
import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.impl.GeminiAIProvider;
import org.gamifiedplatform.ai.provider.impl.RuleBasedEducationalAIProvider;
import org.gamifiedplatform.dto.GeneratedQuestionDto;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.gamifiedplatform.dto.QuizApprovalRequest;
import org.gamifiedplatform.dto.QuizRequest;
import org.gamifiedplatform.entity.Course;
import org.gamifiedplatform.entity.GameType;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;
import org.gamifiedplatform.repository.LessonRepository;
import org.gamifiedplatform.repository.QuizRepository;
import org.gamifiedplatform.service.QuizService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class QuizGenerationModuleTest {

    private static final String GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    private Map<Long, Lesson> lessonsById;
    private List<Quiz> savedQuizzes;
    private MockRestServiceServer mockServer;
    private ResponseParser responseParser;
    private QuizGenerationService quizGenerationService;

    @BeforeEach
    void setUp() {
        lessonsById = new HashMap<>();
        savedQuizzes = new ArrayList<>();

        Course science = Course.builder().courseId(1L).title("Science").grade(5).build();
        Lesson lesson = Lesson.builder()
                .lessonId(10L)
                .title("Photosynthesis")
                .description("Chlorophyll inside green leaves absorbs sunlight to turn water and carbon dioxide into glucose.")
                .course(science)
                .gameType(GameType.BALLOON_POP)
                .build();
        lessonsById.put(10L, lesson);

        savedQuizzes.add(Quiz.builder()
                .quizId(100L)
                .lesson(lesson)
                .question("Existing duplicate question?")
                .option1("A").option2("B").option3("C").option4("D")
                .correctAnswer("A")
                .build());

        LessonRepository lessonRepo = proxy(LessonRepository.class, (m, a) -> switch (m) {
            case "findById" -> Optional.ofNullable(lessonsById.get(a[0]));
            default -> null;
        });
        QuizRepository quizRepo = proxy(QuizRepository.class, (m, a) -> switch (m) {
            case "findByLesson_LessonId" -> savedQuizzes.stream()
                    .filter(q -> q.getLesson() != null && q.getLesson().getLessonId().equals(a[0]))
                    .toList();
            case "save" -> {
                Quiz q = (Quiz) a[0];
                q.setQuizId((long) (savedQuizzes.size() + 200));
                savedQuizzes.add(q);
                yield q;
            }
            default -> null;
        });

        RuleBasedEducationalAIProvider fallback = new RuleBasedEducationalAIProvider();
        responseParser = new ResponseParser();
        GeminiAIProvider gemini = new GeminiAIProvider(fallback, responseParser, new RestTemplateBuilder());
        RestTemplate rt = (RestTemplate) ReflectionTestUtils.getField(gemini, "restTemplate");
        assertNotNull(rt);
        mockServer = MockRestServiceServer.createServer(rt);
        ReflectionTestUtils.setField(gemini, "apiKey", "dummy-key");
        ReflectionTestUtils.setField(gemini, "model", "gemini-3.5-flash-lite");
        ReflectionTestUtils.setField(gemini, "maxRetries", 0);
        ReflectionTestUtils.setField(gemini, "maxSchemaRetries", 0);

        PromptBuilder promptBuilder = new PromptBuilder();
        QuestionGenerator questionGenerator = new QuestionGenerator(gemini, promptBuilder);
        QuizService quizService = new QuizService(quizRepo, lessonRepo);

        quizGenerationService = new QuizGenerationService(
                questionGenerator, promptBuilder, responseParser, fallback, lessonRepo, quizRepo, quizService
        );
    }

    @Test
    void geminiQuestionGeneration_GroundsPromptInLessonAndDoesNotAutoSave() {
        String rawQuestions = """
                [
                  {
                    "question": "Which pigment in leaves absorbs sunlight?",
                    "option1": "Chlorophyll",
                    "option2": "Hemoglobin",
                    "option3": "Salt",
                    "option4": "Sand",
                    "correctAnswer": "A",
                    "explanation": "Chlorophyll absorbs sunlight.",
                    "questionType": "MCQ",
                    "difficulty": "EASY",
                    "xpReward": 15
                  },
                  {
                    "question": "Existing duplicate question?",
                    "option1": "A",
                    "option2": "B",
                    "option3": "C",
                    "option4": "D",
                    "correctAnswer": "A",
                    "explanation": "Duplicate check test question.",
                    "questionType": "MCQ",
                    "difficulty": "EASY",
                    "xpReward": 10
                  }
                ]
                """;
        String geminiPayload = wrapGeminiText(rawQuestions);

        mockServer.expect(once(), requestTo(GEMINI_URL))
                .andExpect(content().string(containsString("Chlorophyll inside green leaves absorbs sunlight")))
                .andRespond(withSuccess(geminiPayload, MediaType.APPLICATION_JSON));

        int initialDbCount = savedQuizzes.size();

        QuestionGenerateRequestDto req = QuestionGenerateRequestDto.builder()
                .lessonId(10L)
                .difficulty("EASY")
                .numberOfQuestions(2)
                .questionType("MCQ")
                .build();

        List<GeneratedQuestionDto> result = quizGenerationService.generateQuestions(req);

        mockServer.verify();
        // Existing DB duplicate was filtered out, Answer "A" was repaired to "Chlorophyll"
        assertEquals(1, result.size());
        assertEquals("Chlorophyll", result.get(0).getCorrectAnswer());
        assertEquals("GoogleGeminiAI", result.get(0).getProvider());
        assertFalse(result.get(0).isFallbackUsed());
        // Generation alone must NOT save to DB before teacher approval
        assertEquals(initialDbCount, savedQuizzes.size());
    }

    @Test
    void jsonValidation_RejectsMissingAnswersDuplicateQuestionsAndBadOptions() {
        String mixedJson = """
                [
                  {
                    "question": "Missing answer question?",
                    "option1": "A", "option2": "B", "option3": "C", "option4": "D",
                    "correctAnswer": "",
                    "explanation": "Missing answer.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  },
                  {
                    "question": "Mismatched answer question?",
                    "option1": "One", "option2": "Two", "option3": "Three", "option4": "Four",
                    "correctAnswer": "Five",
                    "explanation": "Mismatched option.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  },
                  {
                    "question": "Duplicate option question?",
                    "option1": "Same", "option2": "Same", "option3": "Three", "option4": "Four",
                    "correctAnswer": "Same",
                    "explanation": "Duplicate options.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  },
                  {
                    "question": "Valid question?",
                    "option1": "Glucose", "option2": "Salt", "option3": "Iron", "option4": "Clay",
                    "correctAnswer": "glucose",
                    "explanation": "Plants produce glucose.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  },
                  {
                    "question": "Valid question?",
                    "option1": "Glucose", "option2": "Salt", "option3": "Iron", "option4": "Clay",
                    "correctAnswer": "Glucose",
                    "explanation": "Duplicate question text.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  }
                ]
                """;

        // Strict Draft-07 JSON Schema + semantic validator rejects the entire batch containing invalid/duplicate entries
        var strictResult = responseParser.parseQuestionsWithValidation(
                mixedJson,
                QuestionGenerateRequestDto.builder().questionType("MCQ").numberOfQuestions(5).build(),
                Set.of()
        );
        assertFalse(strictResult.validation().valid());
        assertTrue(strictResult.questions().isEmpty());

        // Single valid question passes formal JSON Schema + semantic validation and normalizes case
        String singleValid = """
                [
                  {
                    "question": "Valid question?",
                    "option1": "Glucose", "option2": "Salt", "option3": "Iron", "option4": "Clay",
                    "correctAnswer": "glucose",
                    "explanation": "Plants produce glucose.",
                    "questionType": "MCQ", "difficulty": "EASY", "xpReward": 10
                  }
                ]
                """;
        List<GeneratedQuestionDto> validated = responseParser.parseAndValidateQuestions(
                singleValid,
                QuestionGenerateRequestDto.builder().questionType("MCQ").numberOfQuestions(5).build(),
                Set.of()
        );

        assertEquals(1, validated.size());
        assertEquals("Valid question?", validated.get(0).getQuestion());
        assertEquals("Glucose", validated.get(0).getCorrectAnswer());
        assertTrue(validated.get(0).isSchemaValidated());
    }

    @Test
    void invalidJsonOrGeminiFailure_FallsBackExplicitlyAndMarksFallbackUsed() {
        mockServer.expect(once(), requestTo(GEMINI_URL))
                .andRespond(withSuccess(wrapGeminiText("NOT VALID JSON AT ALL"), MediaType.APPLICATION_JSON));

        QuestionGenerateRequestDto req = QuestionGenerateRequestDto.builder()
                .lessonId(10L)
                .topic("Photosynthesis")
                .difficulty("MEDIUM")
                .numberOfQuestions(3)
                .questionType("MCQ")
                .build();

        List<GeneratedQuestionDto> invalidJsonResult = quizGenerationService.generateQuestions(req);
        mockServer.verify();
        assertEquals(3, invalidJsonResult.size());
        assertTrue(invalidJsonResult.stream().allMatch(GeneratedQuestionDto::isFallbackUsed));
        assertTrue(invalidJsonResult.stream().allMatch(q -> "RuleBasedEducationalAI".equals(q.getProvider())));

        mockServer.reset();
        mockServer.expect(once(), requestTo(GEMINI_URL))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"status\":\"INTERNAL\",\"message\":\"Backend failure\"}}"));

        List<GeneratedQuestionDto> httpErrorResult = quizGenerationService.generateQuestions(req);
        mockServer.verify();
        assertEquals(3, httpErrorResult.size());
        assertTrue(httpErrorResult.stream().allMatch(GeneratedQuestionDto::isFallbackUsed));
    }

    @Test
    void approvalWorkflow_SavesOnlyUponTeacherApprovalAndRejectsInvalidQuiz() {
        QuizRequest invalidAns = new QuizRequest();
        invalidAns.setQuestion("Bad question?");
        invalidAns.setOption1("A");
        invalidAns.setOption2("B");
        invalidAns.setCorrectAnswer("Z");

        QuizApprovalRequest badApproval = QuizApprovalRequest.builder()
                .lessonId(10L)
                .questions(List.of(invalidAns))
                .build();

        assertThrows(IllegalArgumentException.class, () -> quizGenerationService.approveAndSaveQuestions(badApproval));

        QuizRequest approved = new QuizRequest();
        approved.setQuestion("What sugar do plants make during photosynthesis?");
        approved.setOption1("Glucose");
        approved.setOption2("Salt");
        approved.setOption3("Oil");
        approved.setOption4("Wax");
        approved.setCorrectAnswer("Glucose");
        approved.setXpReward(20);

        List<Quiz> persisted = quizGenerationService.approveAndSaveQuestions(
                QuizApprovalRequest.builder().lessonId(10L).questions(List.of(approved)).build()
        );

        assertEquals(1, persisted.size());
        assertEquals("Glucose", persisted.get(0).getCorrectAnswer());
        assertEquals(2, savedQuizzes.size());
    }

    private String wrapGeminiText(String innerText) {
        String escaped = innerText
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" + escaped + "\"}]}}]}";
    }

    @FunctionalInterface
    private interface RepoInvocation {
        Object invoke(String method, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, RepoInvocation handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (p, m, a) -> handler.invoke(m.getName(), a)
        );
    }
}
