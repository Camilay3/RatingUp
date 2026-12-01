package com.quadcore.Ratingup.dto.game;

import com.quadcore.Ratingup.enums.SkillLevel;

public record LeaderboardEntryDTO(
        int rank,
        Long userId,
        String nickname,
        String avatarUrl,
        int rating,
        int gamesPlayed,
        int wins,
        int losses,
        int draws,
        SkillLevel skillLevel
) {
}
