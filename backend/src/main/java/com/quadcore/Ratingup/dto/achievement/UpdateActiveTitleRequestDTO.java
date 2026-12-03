package com.quadcore.Ratingup.dto.achievement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateActiveTitleRequestDTO(
        @NotBlank(message = "Título é obrigatório")
        @Size(max = 50, message = "O título deve ter no máximo 50 caracteres")
        String title
) {
}
