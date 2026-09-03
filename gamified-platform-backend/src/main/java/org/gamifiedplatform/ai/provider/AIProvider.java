package org.gamifiedplatform.ai.provider;

import org.gamifiedplatform.dto.*;
import java.util.List;

public interface AIProvider {
    String getProviderName();
    boolean isAvailable();
    AIChatResponseDto generateChatAnswer(AIChatRequestDto request, String prompt);
    StoryResponseDto generateStory(StoryRequestDto request, String prompt);
    List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto request, String prompt);
}
