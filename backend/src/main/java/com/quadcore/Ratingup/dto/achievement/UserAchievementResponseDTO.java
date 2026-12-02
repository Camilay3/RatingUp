package com.quadcore.Ratingup.dto.achievement;

import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.model.profile.UserAchievement;

import java.time.LocalDateTime;

public record UserAchievementResponseDTO(
        Long achievementId,
        String code,
        String title,
        String description,
        AchievementCategory category,
        AchievementType type,
        int currentProgress,
        int targetValue,
        int progressPercentage,
        boolean isCompleted,
        LocalDateTime completedAt,
        int rewardExperience,
        String rewardTitle
) {
    public UserAchievementResponseDTO(UserAchievement userAchievement) {
        this(
                userAchievement.getAchievement().getId(),
                userAchievement.getAchievement().getCode(),
                userAchievement.getAchievement().getTitle(),
                userAchievement.getAchievement().getDescription(),
                userAchievement.getAchievement().getCategory(),
                userAchievement.getAchievement().getType(),
                userAchievement.getCurrentProgress(),
                userAchievement.getAchievement().getTargetValue(),
                userAchievement.getProgressPercentage(),
                userAchievement.isCompleted(),
                userAchievement.getCompletedAt(),
                userAchievement.getAchievement().getRewardExperience(),
                userAchievement.getAchievement().getRewardTitle()
        );
    }
}
