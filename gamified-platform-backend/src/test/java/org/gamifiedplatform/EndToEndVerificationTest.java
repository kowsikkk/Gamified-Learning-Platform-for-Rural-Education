package org.gamifiedplatform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.gamifiedplatform.ai.service.RetrievalService;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.service.ParentAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full local end-to-end verification across all 4 roles, parent activation & multi-child linking,
 * server-side scoring, duplicate prevention, offline sync, adaptive learning, analytics,
 * certificate PDF + QR verification, and English/Tamil RAG retrieval evaluation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndVerificationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StudentRepository studentRepo;
    @Autowired private ParentRepository parentRepo;
    @Autowired private ParentAccountService parentAccountService;
    @Autowired private BadgeRepository badgeRepo;
    @Autowired private RetrievalService retrievalService;

    @Test
    void fullEndToEndWorkflow_AllFourRoles_Scoring_OfflineSync_ParentMultiChild_Certificates_And_RAG() throws Exception {
        // Seed standard badges used by scoring/gamification
        for (String[] b : new String[][]{
                {"Beginner", "Complete first quiz", "🌱"},
                {"Perfect Score", "Score 100%", "💯"},
                {"Learning Champion", "Complete 10 lessons", "🏆"},
                {"Quiz Master", "500 XP", "🎯"},
                {"Streak Hero", "7 day streak", "🔥"}
        }) {
            if (badgeRepo.findByBadgeName(b[0]).isEmpty()) {
                badgeRepo.save(Badge.builder().badgeName(b[0]).description(b[1]).image(b[2]).build());
            }
        }

        // 1. Admin login (bootstrapped securely via AdminBootstrapRunner)
        long t0 = System.nanoTime();
        String adminToken = login("admin@test.local", "TestAdminPassword!123", "ADMIN");
        long adminLoginMs = (System.nanoTime() - t0) / 1_000_000;
        assertNotNull(adminToken);

        // 2. Admin creates Teacher
        MvcResult teacherRes = mockMvc.perform(post("/admin/teacher")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Meena Teacher",
                                "email", "meena.e2e@edu.local",
                                "password", "TeacherPass!123",
                                "subject", "Science"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(teacherRes.getResponse().getContentAsString()).path("success").asBoolean());

        String teacherToken = login("meena.e2e@edu.local", "TeacherPass!123", "TEACHER");

        // Zero-course teacher receives empty/zero analytics (no global data leak)
        MvcResult emptyAn = mockMvc.perform(get("/teacher/analytics")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode emptyAnData = objectMapper.readTree(emptyAn.getResponse().getContentAsString()).path("data");
        assertEquals(0, emptyAnData.path("totalStudentsEnrolled").asInt());
        assertEquals(0.0, emptyAnData.path("classAverageScore").asDouble());

        // 3. Teacher creates Course, Lesson (with Tamil + English description), and Quizzes
        MvcResult courseRes = mockMvc.perform(post("/teacher/course")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Science Grade 5",
                                "description", "Plants and Water Cycle",
                                "difficulty", "Easy",
                                "grade", 5
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode courseNode = objectMapper.readTree(courseRes.getResponse().getContentAsString()).path("data");
        long courseId = courseNode.path("courseId").asLong();
        assertEquals("EASY", courseNode.path("difficulty").asText()); // Normalized uppercase

        MvcResult lessonRes = mockMvc.perform(post("/teacher/lesson")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "courseId", courseId,
                                "title", "Photosynthesis in Green Plants",
                                "description", "Green plants use chlorophyll, sunlight, water, and carbon dioxide to make food and release oxygen. பச்சை தாவரங்கள் ஒளிச்சேர்க்கை மூலம் சூரிய ஒளியையும் பச்சையத்தையும் பயன்படுத்தி உணவு தயாரிக்கின்றன.",
                                "gameType", "BALLOON_POP"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long lessonId = objectMapper.readTree(lessonRes.getResponse().getContentAsString()).path("data").path("lessonId").asLong();

        // Teacher generates & explicitly approves AI questions (fallback provider since no key in test profile)
        MvcResult qGenRes = mockMvc.perform(post("/api/ai/question-generator")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lessonId", lessonId,
                                "topic", "Photosynthesis",
                                "studentClass", "5",
                                "difficulty", "EASY",
                                "questionType", "MCQ",
                                "numberOfQuestions", 2
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode genQuestions = objectMapper.readTree(qGenRes.getResponse().getContentAsString()).path("data");
        assertTrue(genQuestions.size() >= 1);

        // Save 2 verified quiz questions via approve endpoint
        MvcResult approveRes = mockMvc.perform(post("/api/ai/question-generator/approve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lessonId", lessonId,
                                "questions", List.of(
                                        Map.of("question", "Which pigment traps sunlight?", "option1", "Chlorophyll", "option2", "Salt", "option3", "Sand", "option4", "Iron", "correctAnswer", "Chlorophyll", "xpReward", 20),
                                        Map.of("question", "Which gas do plants release?", "option1", "Oxygen", "option2", "Smoke", "option3", "Dust", "option4", "Helium", "correctAnswer", "Oxygen", "xpReward", 20)
                                )
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode savedQuizzes = objectMapper.readTree(approveRes.getResponse().getContentAsString()).path("data");
        long q1Id = savedQuizzes.get(0).path("quizId").asLong();
        long q2Id = savedQuizzes.get(1).path("quizId").asLong();

        // 4. Student 1 registers -> parent created inactive
        mockMvc.perform(post("/student/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Kavya Raman",
                                "email", "kavya.e2e@edu.local",
                                "password", "StudentPass!123",
                                "school", "Rural Model School",
                                "studentClass", "5",
                                "village", "Madurai Rural",
                                "parentName", "Raman Parent",
                                "parentEmail", "raman.e2e@edu.local",
                                "parentMobile", "9876543210",
                                "parentRelationship", "Father"
                        ))))
                .andExpect(status().isOk());

        // Inactive parent cannot log in yet
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "raman.e2e@edu.local",
                                "password", "AnyPass!123",
                                "role", "PARENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Activate parent with one-time hashed token
        Student child1 = studentRepo.findByEmail("kavya.e2e@edu.local").orElseThrow();
        Parent parent = parentRepo.findByEmail("raman.e2e@edu.local").orElseThrow();
        String activationToken = parentAccountService.createActivationToken(parent, child1, "ACTIVATION");

        mockMvc.perform(post("/api/public/parent/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", activationToken,
                                "password", "ParentStrong!123"
                        ))))
                .andExpect(status().isOk());

        // Reusing same token fails
        mockMvc.perform(post("/api/public/parent/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", activationToken,
                                "password", "AnotherPass!123"
                        ))))
                .andExpect(status().isBadRequest());

        // 5. Register Student 2 (sibling) using SAME parent email -> must succeed without crashing & NOT auto-link!
        mockMvc.perform(post("/student/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Arjun Raman",
                                "email", "arjun.e2e@edu.local",
                                "password", "StudentPass!123",
                                "school", "Rural Model School",
                                "studentClass", "5",
                                "village", "Madurai Rural",
                                "parentName", "Raman Parent",
                                "parentEmail", "raman.e2e@edu.local",
                                "parentMobile", "9876543210",
                                "parentRelationship", "Father"
                        ))))
                .andExpect(status().isOk());

        Student child2 = studentRepo.findByEmail("arjun.e2e@edu.local").orElseThrow();
        assertFalse(Boolean.TRUE.equals(child2.getParentLinkVerified())); // Not auto-linked!

        // Confirm sibling link with one-time LINK_CHILD token
        String linkToken = parentAccountService.createActivationToken(parent, child2, "LINK_CHILD");
        mockMvc.perform(post("/api/public/parent/confirm-link").param("token", linkToken))
                .andExpect(status().isOk());

        String parentToken = login("raman.e2e@edu.local", "ParentStrong!123", "PARENT");
        MvcResult childrenRes = mockMvc.perform(get("/parent/children")
                        .header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(2, objectMapper.readTree(childrenRes.getResponse().getContentAsString()).path("data").size());

        // 6. Student 1 logs in, fetches online quiz (verifying correctAnswer is NOT exposed)
        String studentToken = login("kavya.e2e@edu.local", "StudentPass!123", "STUDENT");
        MvcResult onlineQuizRes = mockMvc.perform(get("/student/quiz/" + lessonId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode qArray = objectMapper.readTree(onlineQuizRes.getResponse().getContentAsString()).path("data");
        assertTrue(qArray.get(0).path("correctAnswer").isMissingNode());

        // 7. Server-side quiz submission (spoofed client XP=99999 must be IGNORED!)
        long tSubmit = System.nanoTime();
        MvcResult subRes = mockMvc.perform(post("/student/quiz/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "attemptId", "e2e-att-1",
                                "lessonId", lessonId,
                                "xpEarned", 99999,
                                "coinsEarned", 99999,
                                "timeSpentSeconds", 42,
                                "answers", List.of(
                                        Map.of("questionId", q1Id, "selectedAnswer", "Chlorophyll"),
                                        Map.of("questionId", q2Id, "selectedAnswer", "Oxygen")
                                )
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long submitMs = (System.nanoTime() - tSubmit) / 1_000_000;
        JsonNode subData = objectMapper.readTree(subRes.getResponse().getContentAsString()).path("data");
        assertEquals("SYNCED", subData.path("status").asText());
        assertEquals(100, subData.path("scorePercentage").asInt());
        assertEquals(40, subData.path("xpAwarded").asInt()); // Calculated server-side (20+20), NOT 99999!
        assertEquals(4, subData.path("coinsAwarded").asInt()); // 2 coins * 2 correct

        // 8. Duplicate submission with same attemptId must award ZERO extra XP/coins
        MvcResult dupRes = mockMvc.perform(post("/student/quiz/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "attemptId", "e2e-att-1",
                                "lessonId", lessonId,
                                "answers", List.of(
                                        Map.of("questionId", q1Id, "selectedAnswer", "Chlorophyll"),
                                        Map.of("questionId", q2Id, "selectedAnswer", "Oxygen")
                                )
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dupData = objectMapper.readTree(dupRes.getResponse().getContentAsString()).path("data");
        assertEquals("DUPLICATE_IGNORED", dupData.path("status").asText());
        assertEquals(0, dupData.path("xpAwarded").asInt());

        // 9. Offline bundle download + offline sync (including duplicate + lower-score conflict)
        mockMvc.perform(get("/student/downloadLesson/" + lessonId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bundleVersion").value("2.0.0"));

        MvcResult syncRes = mockMvc.perform(post("/student/syncProgress")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "items", List.of(
                                        Map.of("clientSyncId", "e2e-att-1", "lessonId", lessonId, "answers", List.of(Map.of("questionId", q1Id, "selectedAnswer", "Chlorophyll"))),
                                        Map.of("clientSyncId", "e2e-low-score", "lessonId", lessonId, "answers", List.of(Map.of("questionId", q1Id, "selectedAnswer", "Salt")))
                                )
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode syncStatuses = objectMapper.readTree(syncRes.getResponse().getContentAsString()).path("data").path("itemStatuses");
        assertEquals("DUPLICATE_IGNORED", syncStatuses.path("e2e-att-1").asText());
        assertEquals("CONFLICT_SERVER_WON", syncStatuses.path("e2e-low-score").asText());

        // 10. Direct syncRewards must be rejected
        mockMvc.perform(post("/student/syncRewards")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"offlineXp\":500,\"offlineCoins\":200}"))
                .andExpect(status().isBadRequest());

        // 11. Leaderboard privacy check (zero email/parent PII)
        MvcResult lbRes = mockMvc.perform(get("/leaderboard")).andExpect(status().isOk()).andReturn();
        String lbJson = lbRes.getResponse().getContentAsString();
        assertFalse(lbJson.contains("kavya.e2e@edu.local"));
        assertFalse(lbJson.contains("9876543210"));
        assertTrue(lbJson.contains("Kavya R."));

        // 12. Adaptive Learning (BKT) + K-Means Clusters + AI Status + Real Analytics
        mockMvc.perform(get("/api/ai/status").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.geminiConfigured").value(false))
                .andExpect(jsonPath("$.data.retrievalMode").value("LOCAL_TFIDF_LEXICAL"));

        MvcResult adaptRes = mockMvc.perform(get("/student/adaptive/overview")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode adaptItem = objectMapper.readTree(adaptRes.getResponse().getContentAsString()).path("data").get(0);
        assertEquals("ADVANCE_CHALLENGE", adaptItem.path("action").asText());
        assertEquals("BKT", adaptItem.path("algorithm").asText());
        assertEquals("CONFIGURED_PRIOR", adaptItem.path("parameterSource").asText());
        assertEquals(2, adaptItem.path("observationCount").asInt(), "Duplicate offline sync must NOT double-update BKT");
        assertTrue(adaptItem.path("masteryProbability").asDouble() > 0.80);

        mockMvc.perform(get("/leaderboard/paged?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].rank").value(1));

        mockMvc.perform(get("/teacher/analytics/clusters?k=3").header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INSUFFICIENT_DATA"));

        mockMvc.perform(get("/parent/child/mastery").header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].algorithm").value("BKT"));

        mockMvc.perform(get("/student/analytics").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quizAccuracy").value(100.0));

        mockMvc.perform(get("/teacher/analytics").header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.classAverageScore").value(100.0));

        mockMvc.perform(get("/parent/analytics").header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completedLessons").value(1));

        mockMvc.perform(get("/admin/analytics").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStudents").value(2))
                .andExpect(jsonPath("$.data.totalLessonsCompleted").value(1));

        // 13. Certificate issuance, PDF download & QR verification
        MvcResult certRes = mockMvc.perform(get("/student/certificate/" + courseId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        String verifyCode = objectMapper.readTree(certRes.getResponse().getContentAsString()).path("data").path("verificationCode").asText();

        byte[] pdfBytes = mockMvc.perform(get("/student/certificate/download/" + courseId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 500);

        byte[] qrBytes = mockMvc.perform(get("/api/public/verify-certificate/" + verifyCode + "/qr"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(qrBytes.length > 100);

        // 14. RAG retrieval evaluation (English, Tamil, and Out-of-Context)
        var enRag = retrievalService.retrieveRelevantPassages(lessonId, "How do green plants use chlorophyll?", "5");
        var taRag = retrievalService.retrieveRelevantPassages(lessonId, "பச்சையம் ஒளிச்சேர்க்கை உணவு", "5");
        var oorRag = retrievalService.retrieveRelevantPassages(lessonId, "Who won the cricket world cup trophy?", "5");

        assertTrue(enRag.contextFound());
        assertTrue(taRag.contextFound());
        assertFalse(oorRag.contextFound());

        System.out.printf("E2E_METRICS adminLoginMs=%d submitMs=%d ragEnTop=%.3f ragTaTop=%.3f ragOorFound=%s pdfBytes=%d qrBytes=%d%n",
                adminLoginMs,
                submitMs,
                enRag.passages().get(0).similarity(),
                taRag.passages().get(0).similarity(),
                oorRag.contextFound(),
                pdfBytes.length,
                qrBytes.length);
    }

    private String login(String email, String password, String role) throws Exception {
        MvcResult res = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password, "role", role))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }
}
