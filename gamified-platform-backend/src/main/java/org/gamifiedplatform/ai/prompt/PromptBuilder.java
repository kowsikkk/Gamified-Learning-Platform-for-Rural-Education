package org.gamifiedplatform.ai.prompt;

import org.gamifiedplatform.dto.AIChatRequestDto;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.gamifiedplatform.dto.StoryRequestDto;
import org.springframework.stereotype.Component;

@Component
public class PromptBuilder {

    public String buildChatPrompt(AIChatRequestDto req) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are 'Vidyabot', a friendly, enthusiastic, and patient AI tutor helping a rural school student.\n");
        sb.append("Student Grade/Class: Class ").append(req.getStudentClass() != null ? req.getStudentClass() : "5").append("\n");
        if (req.getSubject() != null) sb.append("Subject: ").append(req.getSubject()).append("\n");
        if (req.getChapter() != null) sb.append("Chapter: ").append(req.getChapter()).append("\n");
        if (req.getCurrentTask() != null) sb.append("Current Learning Task: ").append(req.getCurrentTask()).append("\n");
        if (req.getCurrentQuestions() != null && !req.getCurrentQuestions().isEmpty()) {
            sb.append("Recent Quiz Questions: ").append(String.join("; ", req.getCurrentQuestions())).append("\n");
        }
        sb.append("Language Preference: ").append("ta".equalsIgnoreCase(req.getLanguage()) ? "Tamil with simple English terms" : "Simple English with friendly tone").append("\n\n");
        
        sb.append("Student Question: \"").append(req.getQuestion()).append("\"\n\n");
        sb.append("INSTRUCTIONS FOR RESPONSE:\n");
        sb.append("1. Keep the language extremely simple and age-appropriate for Class ").append(req.getStudentClass() != null ? req.getStudentClass() : "5").append(".\n");
        sb.append("2. Use relatable real-world analogies (trees, farming, playground, animals, sweets, bicycles).\n");
        sb.append("3. Keep explanation short (3-5 sentences maximum).\n");
        sb.append("4. Give 2 fun quick facts or bullet points.\n");
        sb.append("5. End with an encouraging closing remark (e.g., 'You're doing great! Keep exploring! ⭐').\n");
        return sb.toString();
    }

    public String buildStoryPrompt(StoryRequestDto req) {
        StringBuilder sb = new StringBuilder();
        String style = req.getStyle() != null ? req.getStyle() : getStyleForClass(req.getStudentClass());
        sb.append("You are an expert children's educational storyteller.\n");
        sb.append("Topic: ").append(req.getTopic()).append("\n");
        sb.append("Target Audience: Class ").append(req.getStudentClass() != null ? req.getStudentClass() : "4").append(" rural students.\n");
        sb.append("Story Style: ").append(style).append("\n");
        sb.append("Language: ").append("ta".equalsIgnoreCase(req.getLanguage()) ? "Tamil" : "English").append("\n\n");
        sb.append("REQUIREMENTS:\n");
        sb.append("1. Create cute relatable characters (e.g. Raju, Meena, Chintu the squirrel, Babban the puppy).\n");
        sb.append("2. Weave the core educational concept naturally into a captivating 3-paragraph story.\n");
        sb.append("3. Include clear learning objective, 2 real-life examples, a moral takeaway, and a 1-sentence summary.\n");
        return sb.toString();
    }

    public String buildQuestionGenerationPrompt(QuestionGenerateRequestDto req) {
        StringBuilder sb = new StringBuilder();
        sb.append("Generate ").append(req.getNumberOfQuestions()).append(" educational questions for Class ")
                .append(req.getStudentClass() != null ? req.getStudentClass() : "5")
                .append(" on the topic: '").append(req.getTopic()).append("'.\n");
        sb.append("Difficulty: ").append(req.getDifficulty() != null ? req.getDifficulty() : "MEDIUM").append("\n");
        sb.append("Question Type: ").append(req.getQuestionType() != null ? req.getQuestionType() : "MCQ").append("\n");
        sb.append("Format strictly as JSON with fields: question, option1, option2, option3, option4, correctAnswer, explanation, difficulty, xpReward.\n");
        return sb.toString();
    }

    private String getStyleForClass(String studentClass) {
        try {
            int grade = Integer.parseInt(studentClass.replaceAll("[^0-9]", ""));
            if (grade <= 3) return "CARTOON_STYLE (Simple, playful, animated animals)";
            if (grade <= 5) return "ADVENTURE_STYLE (Treasure hunt, village explorer)";
            return "REAL_WORLD_STYLE (Science inventions, real-life practical journey)";
        } catch (Exception e) {
            return "ADVENTURE_STYLE";
        }
    }
}
