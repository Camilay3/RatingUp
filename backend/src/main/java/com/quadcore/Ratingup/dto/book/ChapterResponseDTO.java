package com.quadcore.Ratingup.dto.book;

import com.quadcore.Ratingup.model.book.Chapters;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Representação de um capítulo para o painel administrativo")
public record ChapterResponseDTO(

        @Schema(description = "Identificador único do capítulo", example = "1")
        Long id,

        @Schema(description = "Título do capítulo", example = "Introdução ao Xadrez")
        String title,

        @Schema(description = "Descrição do capítulo", example = "Conceitos iniciais do jogo")
        String description,

        @Schema(description = "Ordem de exibição do capítulo", example = "1")
        Integer displayOrder,

        @Schema(description = "Quantidade de subtópicos vinculados ao capítulo", example = "4")
        long subtopicsCount
) {
    public ChapterResponseDTO(Chapters chapter, long subtopicsCount) {
        this(
                chapter.getId(),
                chapter.getTitle(),
                chapter.getDescription(),
                chapter.getDisplayOrder(),
                subtopicsCount
        );
    }
}
