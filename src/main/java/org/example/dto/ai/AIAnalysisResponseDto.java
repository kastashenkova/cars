package org.example.dto.ai;

public record AIAnalysisResponseDto(
        String dealCategory,
        String priority,
        String recommendation,
        String summary
) {
}
