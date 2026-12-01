package com.quadcore.Ratingup.dto.game;

import java.time.LocalDateTime;

public record GameMoveResponseDTO(
        int moveNumber,
        Long playerId,
        String side,
        String from,
        String to,
        String promotion,
        String uci,
        String fenAfter,
        long timeSpentMs,
        long remainingTimeMs,
        LocalDateTime createdAt
) {
}
