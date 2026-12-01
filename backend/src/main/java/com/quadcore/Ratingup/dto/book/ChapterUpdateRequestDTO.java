package com.quadcore.Ratingup.dto.book;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para atualização de um capítulo existente")
public record ChapterUpdateRequestDTO(

        @Schema(description = "Novo título do capítulo", example = "Estratégias Avançadas de Meio-Jogo")
        @Size(min = 3, max = 255, message = "O título deve ter entre 3 e 255 caracteres")
        String title,

        @Schema(description = "Nova descrição do capítulo", example = "Conceitos práticos sobre peões isolados e casas fracas.")
        @Size(max = 2000, message = "A descrição deve ter no máximo 2000 caracteres")
        String description,

        @Schema(description = "Nova ordem de exibição do capítulo", example = "3")
        @Min(value = 1, message = "A ordem de exibição deve ser maior ou igual a 1")
        Integer displayOrder
) {
}
