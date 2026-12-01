package com.quadcore.Ratingup.dto.book;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Lista ordenada de IDs de capítulos para reordenação em lote")
public record ChapterReorderRequestDTO(

        @Schema(description = "IDs dos capítulos na nova ordem desejada", example = "[2, 1, 3]")
        @NotEmpty(message = "A lista de IDs dos capítulos é obrigatória")
        List<@NotNull(message = "ID do capítulo não pode ser nulo") Long> chapterIds
) {
}
