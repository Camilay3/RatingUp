package com.quadcore.Ratingup.dto.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Dados para bloquear ou desbloquear um usuário")
public record AdminUserBlockRequestDTO(

        @Schema(description = "Indica se o usuário deve ser bloqueado (true) ou desbloqueado (false)", example = "true")
        @NotNull(message = "O status de bloqueio é obrigatório")
        Boolean blocked
) {
}
