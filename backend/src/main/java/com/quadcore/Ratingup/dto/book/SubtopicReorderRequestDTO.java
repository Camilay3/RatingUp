package com.quadcore.Ratingup.dto.book;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Lista ordenada de IDs de subtópicos para reordenação em lote dentro de um capítulo")
public record SubtopicReorderRequestDTO(

        @Schema(description = "ID do capítulo cujos subtópicos serão reordenados", example = "1")
        @NotNull(message = "O ID do capítulo é obrigatório")
        Long chapterId,

        @Schema(description = "IDs dos subtópicos na nova ordem desejada", example = "[3, 1, 2]")
        @NotEmpty(message = "A lista de IDs dos subtópicos é obrigatória")
        List<@NotNull(message = "ID do subtópico não pode ser nulo") Long> subtopicIds
) {
}
