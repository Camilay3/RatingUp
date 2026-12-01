package com.quadcore.Ratingup.event;

import com.quadcore.Ratingup.dto.game.TimeControlDTO;

public record MatchFoundEvent(
        Long firstQueueEntryId,
        Long secondQueueEntryId,
        Long firstUserId,
        Long secondUserId,
        Long gameId,
        TimeControlDTO timeControl
) {
}
