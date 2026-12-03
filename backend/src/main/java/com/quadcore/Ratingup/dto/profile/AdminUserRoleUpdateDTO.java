package com.quadcore.Ratingup.dto.profile;

import com.quadcore.Ratingup.enums.Roles;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Dados para alteração da permissão (role) de um usuário")
public record AdminUserRoleUpdateDTO(

        @Schema(description = "Nova role do usuário (USER ou ADMIN)", example = "ADMIN")
        @NotNull(message = "A role é obrigatória")
        Roles role
) {
}
