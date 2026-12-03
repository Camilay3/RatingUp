package com.quadcore.Ratingup.event;

import com.quadcore.Ratingup.dto.game.TimeControlDTO;

public record MatchmakingExpiredEvent(
        Long queueEntryId,
        Long userId,
        TimeControlDTO timeControl
) {
}
