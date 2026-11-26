package org.example;

import java.util.List;
import org.example.dto.ai.AIAnalysisResponseDto;
import org.example.service.CarServiceImpl;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

class AICarServiceTest {

    @Test
    void shouldParseStructuredOutputIntoRecord() {
        ChatModel stubModel = new ChatModel() {
            @Override
            public @NonNull ChatResponse call(@NonNull Prompt prompt) {
                String json = """
                        {
                          "dealCategory": "RENTAL_OFFER",
                          "priority": "HIGH",
                          "recommendation": "APPROVE",
                          "summary": "Strong rental margin at current EUR exchange rate."
                        }
                        """;
                return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
            }
        };

        ChatClient client = ChatClient.builder(stubModel).build();

        var service = new CarServiceImpl(null, List.of(), List.of(), null, client);
        AIAnalysisResponseDto result = service.inspectMarket(
                "Client wants to rent a 2024 Toyota Camry for 14 days at 95 EUR/day. Is this rental offer profitable at the current EUR exchange rate?"
        );

        assertThat(result.dealCategory()).isEqualTo("RENTAL_OFFER");
        assertThat(result.priority()).isEqualTo("HIGH");
        assertThat(result.recommendation()).isEqualTo("APPROVE");
        assertThat(result.summary()).contains("Strong rental margin at current EUR exchange rate.");
    }

    @Test
    void shouldReturnFallbackWhenModelFails() {
        ChatModel failingModel = new ChatModel() {
            @Override
            public @NonNull ChatResponse call(@NonNull Prompt prompt) {
                throw new IllegalStateException("Ollama connection timeout");
            }
        };

        ChatClient client = ChatClient.builder(failingModel).build();
        var service = new CarServiceImpl(null, List.of(), List.of(), null, client);
        AIAnalysisResponseDto result = service.inspectMarket("Some request");

        assertThat(result.dealCategory()).isEqualTo("UNAVAILABLE");
        assertThat(result.priority()).isEqualTo("UNKNOWN");
        assertThat(result.recommendation()).isEqualTo("MANUAL_REVIEW");
        assertThat(result.summary()).contains("AI analysis service is temporarily unavailable. Please, evaluate the deal manually!");
    }
}
