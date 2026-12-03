package com.quadcore.Ratingup.dto.game;

import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;

public record MatchmakingNotificationDTO(
        String type,
        Long queueEntryId,
        Long gameId,
        MatchmakingStatus status,
        String myColor,
        String opponentNickname,
        String opponentAvatarUrl,
        TimeControlCategory timeControlCategory,
        int initialTimeSeconds,
        int incrementSeconds
) {
}
