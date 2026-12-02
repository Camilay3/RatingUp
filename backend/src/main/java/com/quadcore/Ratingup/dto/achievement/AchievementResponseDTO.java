package com.quadcore.Ratingup.dto.achievement;

import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.model.achievement.Achievement;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados de catálogo de uma conquista disponível na plataforma")
public record AchievementResponseDTO(
        @Schema(description = "Identificador único da conquista", example = "1")
        Long id,
        @Schema(description = "Código identificador único da conquista", example = "FIRST_LOGIN")
        String code,
        @Schema(description = "Título exibido ao jogador", example = "Primeiro Login")
        String title,
        @Schema(description = "Descrição detalhada do critério de desbloqueio")
        String description,
        @Schema(description = "Categoria de domínio da conquista", example = "CONSISTENCY")
        AchievementCategory category,
        @Schema(description = "Mecânica de avaliação da conquista", example = "ONE_SHOT")
        AchievementType type,
        @Schema(description = "Meta numérica necessária para concluir a conquista", example = "1")
        int targetValue,
        @Schema(description = "Pontos de experiência concedidos ao desbloquear", example = "25")
        int rewardExperience,
        @Schema(description = "Título honorífico opcional concedido ao desbloquear", nullable = true)
        String rewardTitle
) {
    public AchievementResponseDTO(Achievement achievement) {
        this(
                achievement.getId(),
                achievement.getCode(),
                achievement.getTitle(),
                achievement.getDescription(),
                achievement.getCategory(),
                achievement.getType(),
                achievement.getTargetValue(),
                achievement.getRewardExperience(),
                achievement.getRewardTitle()
        );
    }
}
