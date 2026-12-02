package com.quadcore.Ratingup.dto.achievement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateAchievementProgressRequestDTO(
        @NotBlank(message = "Código da conquista é obrigatório")
        String achievementCode,

        @NotNull(message = "Valor de progresso é obrigatório")
        @Positive(message = "Valor de progresso deve ser positivo")
        Integer progressValue
) {
}
