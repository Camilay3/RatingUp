package com.quadcore.Ratingup.dto.game;

import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;

import java.time.LocalDateTime;

public record MatchmakingQueueResponseDTO(
        Long queueEntryId,
        MatchmakingStatus status,
        int initialTimeSeconds,
        int incrementSeconds,
        TimeControlCategory timeControlCategory,
        int rating,
        Long matchedGameId,
        LocalDateTime joinedAt
) {
}
