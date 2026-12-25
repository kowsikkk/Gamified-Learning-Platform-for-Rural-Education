package org.gamifiedplatform.ai.validation;

import org.gamifiedplatform.ai.parser.ResponseParser;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JsonSchemaValidatorTest {

    private final JsonSchemaValidator validator = new JsonSchemaValidator();
    private final ResponseParser parser = new ResponseParser(validator);

    @Test
    void validQuizArray_PassesSchemaAndSemanticValidation() {
        String json = """
                [
                  {
                    "question": "Which pigment captures sunlight in green leaves?",
                    "option1": "Chlorophyll",
                    "option2": "Hemoglobin",
                    "option3": "Keratin",
                    "option4": "Starch",
                    "correctAnswer": "Chlorophyll",
                    "explanation": "Chlorophyll absorbs solar energy for photosynthesis.",
                    "questionType": "MCQ",
                    "difficulty": "EASY",
                    "xpReward": 15
                  }
                ]
                """;
        var res = parser.parseQuestionsWithValidation(
                json,
                QuestionGenerateRequestDto.builder().questionType("MCQ").difficulty("EASY").numberOfQuestions(1).build(),
                Set.of()
        );
        assertTrue(res.validation().valid());
        assertEquals(1, res.questions().size());
        assertTrue(res.questions().get(0).isSchemaValidated());
    }

    @Test
    void invalidQuiz_RejectsDuplicateOptionsWrongAnswerAndUnsafeScript() {
        String dupOpts = """
                [
                  {
                    "question": "What is 2 + 2?",
                    "option1": "4",
                    "option2": "4",
                    "option3": "3",
                    "option4": "5",
                    "correctAnswer": "4",
                    "explanation": "Two plus two equals four.",
                    "questionType": "MCQ",
                    "difficulty": "EASY",
                    "xpReward": 10
                  }
                ]
                """;
        assertFalse(parser.parseQuestionsWithValidation(dupOpts, null, Set.of()).validation().valid());

        String badRef = """
                [
                  {
                    "question": "What gas do plants release?",
                    "option1": "Oxygen",
                    "option2": "Neon",
                    "option3": "Argon",
                    "option4": "Helium",
                    "correctAnswer": "Nitrogen",
                    "explanation": "Plants release oxygen.",
                    "questionType": "MCQ",
                    "difficulty": "MEDIUM",
                    "xpReward": 20
                  }
                ]
                """;
        assertFalse(parser.parseQuestionsWithValidation(badRef, null, Set.of()).validation().valid());

        String unsafe = """
                [
                  {
                    "question": "<script>alert(1)</script>What is water?",
                    "option1": "H2O",
                    "option2": "CO2",
                    "option3": "O2",
                    "option4": "NaCl",
                    "correctAnswer": "H2O",
                    "explanation": "Water is H2O.",
                    "questionType": "MCQ",
                    "difficulty": "EASY",
                    "xpReward": 10
                  }
                ]
                """;
        assertFalse(parser.parseQuestionsWithValidation(unsafe, null, Set.of()).validation().valid());
    }

    @Test
    void invalidQuiz_RejectsBadDifficultyTypeAndAdditionalProperties() {
        String badDifficulty = """
                [
                  {
                    "question": "Which planet is closest to the sun?",
                    "option1": "Mercury",
                    "option2": "Venus",
                    "option3": "Earth",
                    "option4": "Mars",
                    "correctAnswer": "Mercury",
                    "explanation": "Mercury orbits closest to the sun.",
                    "difficulty": "IMPOSSIBLE",
                    "xpReward": 10,
                    "unexpected": "nope"
                  }
                ]
                """;
        var res = validator.validateQuizJson(badDifficulty);
        assertFalse(res.valid());
        assertTrue(res.errors().stream().anyMatch(e -> e.contains("difficulty")));
        assertTrue(res.errors().stream().anyMatch(e -> e.contains("unexpected")));
    }

    @Test
    void storySchema_ValidatesRequiredFieldsAndSafety() {
        String validStory = """
                {
                  "title": "The Raindrop Journey",
                  "characters": ["Meena", "Droppy"],
                  "storyText": "Meena watched the pond shimmer under the morning sun as tiny raindrops floated upward into fluffy white clouds across the village sky.",
                  "learningObjective": "Understand evaporation and condensation in the water cycle.",
                  "examples": ["Boiling water turning into steam", "Dew forming on morning leaves"],
                  "moral": "Nature recycles water continuously when we protect our ponds.",
                  "summary": "Sunlight heats water into vapor, forming clouds that return as rain."
                }
                """;
        var ok = parser.parseStoryWithValidation(validStory);
        assertTrue(ok.validation().valid());
        assertNotNull(ok.story());
        assertTrue(ok.story().isSchemaValidated());

        String missingFields = "{\"title\": \"Hi\"}";
        assertFalse(parser.parseStoryWithValidation(missingFields).validation().valid());
    }
}
