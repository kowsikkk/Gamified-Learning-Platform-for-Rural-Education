package org.gamifiedplatform.ai.engine;

import org.gamifiedplatform.ai.prompt.PromptBuilder;
import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.StoryRequestDto;
import org.gamifiedplatform.dto.StoryResponseDto;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class StoryGenerator {

    private final AIProvider aiProvider;
    private final PromptBuilder promptBuilder;

    public StoryGenerator(@Qualifier("geminiAIProvider") AIProvider aiProvider,
                          PromptBuilder promptBuilder) {
        this.aiProvider = aiProvider;
        this.promptBuilder = promptBuilder;
    }

    public StoryResponseDto generate(StoryRequestDto req) {
        String prompt = promptBuilder.buildStoryPrompt(req);
        return aiProvider.generateStory(req, prompt);
    }
}
