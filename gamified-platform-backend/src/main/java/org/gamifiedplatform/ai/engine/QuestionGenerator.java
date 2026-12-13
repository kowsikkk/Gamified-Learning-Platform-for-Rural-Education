package org.gamifiedplatform.ai.engine;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.GeneratedQuestionDto;
import org.gamifiedplatform.dto.QuestionGenerateRequestDto;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class QuestionGenerator {

    private final AIProvider aiProvider;
    private final PromptBuilder promptBuilder;

    public QuestionGenerator(@Qualifier("geminiAIProvider") AIProvider aiProvider,
                             PromptBuilder promptBuilder) {
        this.aiProvider = aiProvider;
        this.promptBuilder = promptBuilder;
    }

    public List<GeneratedQuestionDto> generate(QuestionGenerateRequestDto req) {
        String prompt = promptBuilder.buildQuestionGenerationPrompt(req);
        return aiProvider.generateQuestions(req, prompt);
    }

    public List<GeneratedQuestionDto> generateWithPrompt(QuestionGenerateRequestDto req, String groundedPrompt) {
        return aiProvider.generateQuestions(req, groundedPrompt);
    }
}
