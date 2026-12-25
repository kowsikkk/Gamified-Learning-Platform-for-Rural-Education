package org.gamifiedplatform.controller;

import org.gamifiedplatform.config.SecurityConfig;
import org.gamifiedplatform.dto.*;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.exception.GlobalExceptionHandler;
import org.gamifiedplatform.jwt.JwtFilter;
import org.gamifiedplatform.jwt.JwtUtil;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AIController.class, RecommendationController.class})
@Import({SecurityConfig.class, JwtFilter.class, JwtUtil.class, GlobalExceptionHandler.class, AiModulesSecurityIntegrationTest.TestBeans.class})
@TestPropertySource(properties = {
        "jwt.secret=test-only-jwt-secret-key-with-more-than-32-characters-12345",
        "jwt.expiration=86400000"
})
class AiModulesSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    private String studentToken;
    private String teacherToken;
    private String parentToken;

    @BeforeEach
    void initTokens() {
        studentToken = jwtUtil.generateToken("raju@edu.in", "STUDENT");
        teacherToken = jwtUtil.generateToken("teacher@edu.in", "TEACHER");
        parentToken = jwtUtil.generateToken("parent@edu.in", "PARENT");
    }

    @Test
    void unauthenticatedRequests_Return401Unauthorized() throws Exception {
        mockMvc.perform(get("/api/recommendation/student"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/ai/question-generator")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"Plants\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentAndParentAuthorization_EnforcedAcrossAiEndpoints() throws Exception {
        mockMvc.perform(post("/api/ai/question-generator")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"Plants\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/ai/question-generator/approve")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":1,\"questions\":[{\"question\":\"Q?\",\"correctAnswer\":\"A\"}]}"))
                .andExpect(status().isForbidden());

        // Parents cannot use student AI chat or story endpoints directly
        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + parentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":1,\"question\":\"What is photosynthesis?\"}"))
                .andExpect(status().isForbidden());

        // Student CANNOT access another student's AI chat history or recommendations (ID 99 != 50)
        mockMvc.perform(get("/api/ai/chat/history/student/99")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/recommendation/student/99")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Student CAN access their own recommendations and AI chat
        mockMvc.perform(get("/api/recommendation/student")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":1,\"question\":\"What is photosynthesis?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GoogleGeminiAI"));
    }

    @Test
    void teacherAuthorization_AllowsOwnLessonQuestionGenAndBlocksOtherTeacher() throws Exception {
        mockMvc.perform(post("/api/ai/question-generator")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":1,\"topic\":\"Photosynthesis\",\"difficulty\":\"EASY\",\"numberOfQuestions\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].correctAnswer").value("Chlorophyll"));

        // Lesson 2 belongs to another teacher -> 403
        mockMvc.perform(post("/api/ai/question-generator")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":2,\"topic\":\"Algebra\",\"difficulty\":\"EASY\",\"numberOfQuestions\":1}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/ai/question-generator/approve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":1,\"questions\":[{\"question\":\"Q?\",\"option1\":\"A\",\"option2\":\"B\",\"correctAnswer\":\"A\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @TestConfiguration
    static class TestBeans {
        private static final Student RAJU = Student.builder()
                .studentId(50L).name("Raju").email("raju@edu.in").studentClass("5").role(Role.STUDENT).build();
        private static final Teacher TEACHER_ONE = Teacher.builder()
                .teacherId(1L).name("Meena").email("teacher@edu.in").role(Role.TEACHER).build();
        private static final Teacher TEACHER_TWO = Teacher.builder()
                .teacherId(2L).name("Arun").email("other@edu.in").role(Role.TEACHER).build();
        private static final Course COURSE_ONE = Course.builder().courseId(1L).title("Science").teacher(TEACHER_ONE).grade(5).build();
        private static final Course COURSE_TWO = Course.builder().courseId(2L).title("Math").teacher(TEACHER_TWO).grade(6).build();

        @Bean
        StudentRepository studentRepository() {
            return (StudentRepository) Proxy.newProxyInstance(
                    StudentRepository.class.getClassLoader(),
                    new Class<?>[]{StudentRepository.class},
                    (p, m, a) -> switch (m.getName()) {
                        case "hashCode" -> System.identityHashCode(p);
                        case "equals" -> p == a[0];
                        case "toString" -> "StudentRepositoryProxy";
                        case "findByEmail" -> "raju@edu.in".equals(a[0]) ? Optional.of(RAJU) : Optional.empty();
                        default -> Optional.empty();
                    }
            );
        }

        @Bean
        ParentRepository parentRepository() {
            return simpleProxy(ParentRepository.class);
        }

        @Bean
        TeacherRepository teacherRepository() {
            return simpleProxy(TeacherRepository.class);
        }

        @Bean
        CourseRepository courseRepository() {
            return simpleProxy(CourseRepository.class);
        }

        @Bean
        ProgressRepository progressRepository() {
            return simpleProxy(ProgressRepository.class);
        }

        @Bean
        StudentAccessService studentAccessService(StudentRepository sr, ParentRepository pr,
                                                  TeacherRepository tr, CourseRepository cr, ProgressRepository pgr) {
            return new StudentAccessService(sr, pr, tr, cr, pgr);
        }

        @Bean
        StudentService studentService() {
            return new StudentService(null, null, null, null, null, null, null, null, null) {
                @Override
                public Student getProfile(String email) {
                    if ("raju@edu.in".equals(email)) return RAJU;
                    throw new RuntimeException("Student not found");
                }
            };
        }

        @Bean
        LessonService lessonService() {
            return new LessonService(null, null) {
                @Override
                public Lesson getById(Long id) {
                    Course c = (id != null && id == 2L) ? COURSE_TWO : COURSE_ONE;
                    return Lesson.builder().lessonId(id).title("Lesson " + id).course(c).build();
                }
            };
        }

        @Bean
        CourseService courseService() {
            return new CourseService(null, null) {
                @Override
                public void assertCanManageCourse(Authentication auth, Course course) {
                    if (course.getTeacher() == null || !course.getTeacher().getEmail().equalsIgnoreCase(auth.getName())) {
                        throw new AccessDeniedException("Not course owner");
                    }
                }
            };
        }

        @Bean
        AIService aiService() {
            return new AIService(null, null, null, null) {
                @Override
                public AIChatResponseDto askAI(Student student, AIChatRequestDto req) {
                    return AIChatResponseDto.builder()
                            .answer("Grounded explanation")
                            .provider("GoogleGeminiAI")
                            .contextGrounded(true)
                            .fallbackUsed(false)
                            .build();
                }

                @Override
                public List<AIChatHistory> getStudentChatHistory(Long studentId) {
                    return List.of();
                }

                @Override
                public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto req) {
                    return List.of(GeneratedQuestionDto.builder()
                            .question("Which pigment captures light?")
                            .option1("Chlorophyll").option2("Water").option3("Salt").option4("Sand")
                            .correctAnswer("Chlorophyll")
                            .provider("GoogleGeminiAI")
                            .build());
                }

                @Override
                public List<Quiz> approveGeneratedQuestions(QuizApprovalRequest req) {
                    return List.of(Quiz.builder().quizId(1L).question("Q?").correctAnswer("A").build());
                }
            };
        }

        @Bean
        RecommendationService recommendationService() {
            return new RecommendationService(null, null, null) {
                @Override
                public List<LearningRecommendation> getRecommendationsForStudent(Student student) {
                    return List.of(LearningRecommendation.builder()
                            .id(1L).recommendationType("NEXT_LESSON").title("Next: Plants")
                            .reason("Next lesson in Science").priority(80).score(80.0).build());
                }

                @Override
                public List<LearningRecommendation> getRecommendationsByStudentId(Long studentId) {
                    return List.of();
                }
            };
        }

        @Bean
        org.gamifiedplatform.ai.provider.impl.GeminiAIProvider geminiAIProvider() {
            return new org.gamifiedplatform.ai.provider.impl.GeminiAIProvider(
                    new org.gamifiedplatform.ai.provider.impl.RuleBasedEducationalAIProvider(),
                    new org.gamifiedplatform.ai.parser.ResponseParser(),
                    new org.springframework.boot.web.client.RestTemplateBuilder()
            );
        }

        @Bean
        org.gamifiedplatform.ai.embedding.GeminiEmbeddingProvider geminiEmbeddingProvider() {
            return new org.gamifiedplatform.ai.embedding.GeminiEmbeddingProvider(
                    new org.springframework.boot.web.client.RestTemplateBuilder()
            );
        }

        @SuppressWarnings("unchecked")
        private static <T> T simpleProxy(Class<T> type) {
            return (T) Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[]{type},
                    (p, m, a) -> switch (m.getName()) {
                        case "hashCode" -> System.identityHashCode(p);
                        case "equals" -> p == a[0];
                        case "toString" -> type.getSimpleName() + "Proxy";
                        default -> Optional.empty();
                    }
            );
        }
    }
}
