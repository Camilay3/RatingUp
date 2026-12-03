package com.quadcore.Ratingup.dto.game;

import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.TimeControlCategory;

import java.time.LocalDateTime;

public record GameHistoryItemDTO(
        Long gameId,
        Long opponentId,
        String opponentNickname,
        String myColor,
        GameResult result,
        GameEndReason endReason,
        TimeControlCategory timeControlCategory,
        int initialTimeSeconds,
        int incrementSeconds,
        Integer myRatingBefore,
        Integer myRatingChange,
        int moveNumber,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
