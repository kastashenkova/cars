package org.example.dto.ai;

import jakarta.validation.constraints.NotBlank;

public record AIQuestionRequest(
        @NotBlank(message = "{ai-request.validation.not-blank}")
        String question
) {
}
