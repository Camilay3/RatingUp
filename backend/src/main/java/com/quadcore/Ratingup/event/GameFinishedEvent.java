package com.quadcore.Ratingup.event;

import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;

public record GameFinishedEvent(
        Long gameId,
        Long whitePlayerId,
        Long blackPlayerId,
        GameResult result,
        GameEndReason endReason,
        Integer whiteRatingAfter,
        Integer blackRatingAfter
) {
}
