package com.quadcore.Ratingup.dto.achievement;

import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Progresso e status de conclusão de uma conquista vinculada a um usuário")
public record UserAchievementResponseDTO(
        @Schema(description = "ID da conquista no catálogo", example = "10")
        Long achievementId,
        @Schema(description = "Código identificador único da conquista", example = "COMPLETE_10_LESSONS")
        String code,
        @Schema(description = "Título da conquista", example = "Enxadrista Focado")
        String title,
        @Schema(description = "Descrição do objetivo da conquista")
        String description,
        @Schema(description = "Categoria de domínio da conquista", example = "THEORETICAL")
        AchievementCategory category,
        @Schema(description = "Tipo de mecânica da conquista", example = "INCREMENTAL")
        AchievementType type,
        @Schema(description = "Progresso atual acumulado pelo usuário", example = "4")
        int currentProgress,
        @Schema(description = "Valor alvo para conclusão da conquista", example = "10")
        int targetValue,
        @Schema(description = "Percentual concluído entre 0 e 100", example = "40")
        int progressPercentage,
        @Schema(description = "Indica se a conquista já foi concluída", example = "false")
        boolean isCompleted,
        @Schema(description = "Data e hora do desbloqueio, quando concluída", nullable = true)
        LocalDateTime completedAt,
        @Schema(description = "XP concedido ao desbloquear a conquista", example = "200")
        int rewardExperience,
        @Schema(description = "Título honorífico concedido ao desbloquear", nullable = true)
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
