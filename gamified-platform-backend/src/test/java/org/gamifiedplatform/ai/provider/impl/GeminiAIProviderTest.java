package org.gamifiedplatform.ai.provider.impl;

import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiAIProviderTest {

    private static final String TEST_MODEL = "gemini-3.5-flash-lite";
    private static final String TEST_API_KEY = "test-dummy-key-value";
    private static final String EXPECTED_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    private GeminiAIProvider geminiAIProvider;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        geminiAIProvider = new GeminiAIProvider(
                new RuleBasedEducationalAIProvider(),
                new ResponseParser(),
                new RestTemplateBuilder()
        );
        RestTemplate restTemplate = (RestTemplate) ReflectionTestUtils.getField(geminiAIProvider, "restTemplate");
        assertNotNull(restTemplate);
        mockServer = MockRestServiceServer.createServer(restTemplate);
        ReflectionTestUtils.setField(geminiAIProvider, "apiKey", TEST_API_KEY);
        ReflectionTestUtils.setField(geminiAIProvider, "model", TEST_MODEL);
    }

    @Test
    void generateChatAnswer_UsesHeaderAuthAndReturnsGeminiResponse() {
        String geminiPayload = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "Plants use sunlight in their leaves to make food!" }
                        ]
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andExpect(requestTo(not(containsString("key="))))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andRespond(withSuccess(geminiPayload, MediaType.APPLICATION_JSON));

        AIChatRequestDto request = AIChatRequestDto.builder()
                .question("What is photosynthesis?")
                .studentClass("5")
                .subject("Science")
                .language("en")
                .build();

        AIChatResponseDto response = geminiAIProvider.generateChatAnswer(request, "Explain photosynthesis");

        mockServer.verify();
        assertNotNull(response);
        assertEquals("Plants use sunlight in their leaves to make food!", response.getAnswer());
        assertEquals("GoogleGeminiAI", response.getProvider());
        assertFalse(response.isFallbackUsed());
    }

    @Test
    void generateStory_ParsesStructuredGeminiStoryResponse() {
        String geminiPayload = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "```json\\n{\\"title\\":\\"Sunny Leaf Quest\\",\\"characters\\":[\\"Raju\\",\\"Meena\\"],\\"storyText\\":\\"Raju and Meena discovered how green neem leaves absorb warm morning sunlight, air, and water to cook sweet food for the entire tree.\\",\\"learningObjective\\":\\"Learn photosynthesis\\",\\"examples\\":[\\"Neem leaf\\"],\\"moral\\":\\"Stay curious\\",\\"summary\\":\\"Leaves cook food with sunlight.\\"}\\n```"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andRespond(withSuccess(geminiPayload, MediaType.APPLICATION_JSON));

        StoryRequestDto request = StoryRequestDto.builder()
                .topic("Photosynthesis")
                .studentClass("4")
                .language("en")
                .build();

        StoryResponseDto response = geminiAIProvider.generateStory(request, "Tell a story");

        mockServer.verify();
        assertNotNull(response);
        assertEquals("Sunny Leaf Quest", response.getTitle());
        assertEquals("Class 4", response.getClassLevel());
        assertEquals("GoogleGeminiAI", response.getProvider());
        assertFalse(response.isFallbackUsed());
    }

    @Test
    void generateQuestions_ParsesStructuredGeminiQuestions() {
        String geminiPayload = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "[{\\"question\\":\\"What pigment captures sunlight?\\",\\"option1\\":\\"Chlorophyll\\",\\"option2\\":\\"Water\\",\\"option3\\":\\"Salt\\",\\"option4\\":\\"Sand\\",\\"correctAnswer\\":\\"Chlorophyll\\",\\"explanation\\":\\"Chlorophyll absorbs light.\\",\\"questionType\\":\\"MCQ\\",\\"difficulty\\":\\"EASY\\",\\"xpReward\\":20}]"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andRespond(withSuccess(geminiPayload, MediaType.APPLICATION_JSON));

        QuestionGenerateRequestDto request = QuestionGenerateRequestDto.builder()
                .topic("Photosynthesis")
                .difficulty("EASY")
                .studentClass("5")
                .numberOfQuestions(1)
                .build();

        List<GeneratedQuestionDto> questions = geminiAIProvider.generateQuestions(request, "Generate 1 question");

        mockServer.verify();
        assertNotNull(questions);
        assertEquals(1, questions.size());
        assertEquals("Chlorophyll", questions.get(0).getCorrectAnswer());
        assertEquals("GoogleGeminiAI", questions.get(0).getProvider());
        assertFalse(questions.get(0).isFallbackUsed());
    }

    @Test
    void invalidApiResponseOrHttpError_FallsBackSafely() {
        String errorBody = """
                {
                  "error": {
                    "code": 404,
                    "message": "Model not found",
                    "status": "NOT_FOUND"
                  }
                }
                """;

        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorBody));

        AIChatRequestDto chatReq = AIChatRequestDto.builder()
                .question("What is photosynthesis?")
                .studentClass("5")
                .language("en")
                .build();

        AIChatResponseDto chatResponse = geminiAIProvider.generateChatAnswer(chatReq, "Prompt");
        assertNotNull(chatResponse);
        assertTrue(chatResponse.isFallbackUsed());
        assertEquals("RuleBasedEducationalAI", chatResponse.getProvider());
        assertFalse(chatResponse.getAnswer().contains("NOT_FOUND"));
        assertFalse(chatResponse.getAnswer().contains(TEST_API_KEY));

        mockServer.reset();
        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        StoryResponseDto storyResponse = geminiAIProvider.generateStory(
                StoryRequestDto.builder().topic("Fractions").studentClass("4").language("en").build(),
                "Prompt"
        );
        assertNotNull(storyResponse);
        assertTrue(storyResponse.isFallbackUsed());
        assertEquals("RuleBasedEducationalAI", storyResponse.getProvider());
    }

    @Test
    void missingApiKey_UsesFallbackWithoutCallingGemini() {
        ReflectionTestUtils.setField(geminiAIProvider, "apiKey", "");
        assertFalse(geminiAIProvider.isAvailable());

        AIChatResponseDto chat = geminiAIProvider.generateChatAnswer(
                AIChatRequestDto.builder().question("What is gravity?").studentClass("5").language("en").build(),
                "Prompt"
        );
        StoryResponseDto story = geminiAIProvider.generateStory(
                StoryRequestDto.builder().topic("Gravity").studentClass("5").language("en").build(),
                "Prompt"
        );
        List<GeneratedQuestionDto> questions = geminiAIProvider.generateQuestions(
                QuestionGenerateRequestDto.builder().topic("Gravity").difficulty("MEDIUM").numberOfQuestions(2).build(),
                "Prompt"
        );

        mockServer.verify();
        assertTrue(chat.isFallbackUsed());
        assertEquals("RuleBasedEducationalAI", chat.getProvider());
        assertTrue(story.isFallbackUsed());
        assertEquals("RuleBasedEducationalAI", story.getProvider());
        assertEquals(2, questions.size());
        assertTrue(questions.stream().allMatch(GeneratedQuestionDto::isFallbackUsed));
        assertTrue(questions.stream().allMatch(q -> "RuleBasedEducationalAI".equals(q.getProvider())));
        assertTrue(questions.stream().allMatch(q -> q.getFallbackReason() != null && !q.getFallbackReason().isBlank()));
    }

    @Test
    void generateQuestions_RetriesOnceWhenFirstResponseFailsSchemaValidation() {
        String invalidFirst = """
                { "candidates": [ { "content": { "parts": [ { "text": "[{\\"question\\":\\"Bad\\"}]" } ] } } ] }
                """;
        String validSecond = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "[{\\"question\\":\\"Which gas do plants absorb during photosynthesis?\\",\\"option1\\":\\"Carbon Dioxide\\",\\"option2\\":\\"Argon\\",\\"option3\\":\\"Neon\\",\\"option4\\":\\"Helium\\",\\"correctAnswer\\":\\"Carbon Dioxide\\",\\"explanation\\":\\"Leaves take in CO2 via stomata.\\",\\"questionType\\":\\"MCQ\\",\\"difficulty\\":\\"EASY\\",\\"xpReward\\":15}]"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andRespond(withSuccess(invalidFirst, MediaType.APPLICATION_JSON));
        mockServer.expect(once(), requestTo(EXPECTED_URL))
                .andRespond(withSuccess(validSecond, MediaType.APPLICATION_JSON));

        QuestionGenerateRequestDto req = QuestionGenerateRequestDto.builder()
                .topic("Photosynthesis")
                .difficulty("EASY")
                .questionType("MCQ")
                .numberOfQuestions(1)
                .build();

        List<GeneratedQuestionDto> result = geminiAIProvider.generateQuestions(req, "Generate 1 MCQ");
        mockServer.verify();
        assertEquals(1, result.size());
        assertEquals("GoogleGeminiAI", result.get(0).getProvider());
        assertFalse(result.get(0).isFallbackUsed());
        assertTrue(result.get(0).isSchemaValidated());
    }
}
