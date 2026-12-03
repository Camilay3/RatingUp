package com.quadcore.Ratingup.dto.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para atualização de um usuário pelo administrador")
public record AdminUserUpdateRequestDTO(

        @Schema(description = "Nome completo do usuário", example = "Maria da Silva Souza")
        @Size(min = 10, max = 100, message = "O Nome deve ter entre 10 e 100 caracteres")
        String name,

        @Schema(description = "Nickname único do usuário", example = "mariachess")
        @Size(min = 8, max = 16, message = "O nickname deve ter entre 8 a 16 caracteres")
        String nickname,

        @Schema(description = "Email único do usuário", example = "maria@ratingup.com")
        @Email(message = "Formato de email inválido!")
        String email,

        @Schema(description = "Telefone com apenas números (8 a 11 dígitos)", example = "85999998888")
        @Pattern(regexp = "\\d{8,11}", message = "Telefone deve conter apenas números, entre 8 e 11 dígitos")
        String telefone
) {
}
