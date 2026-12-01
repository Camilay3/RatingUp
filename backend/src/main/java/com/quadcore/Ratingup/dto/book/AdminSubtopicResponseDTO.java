package com.quadcore.Ratingup.dto.book;

import com.quadcore.Ratingup.enums.SubtopicType;
import com.quadcore.Ratingup.model.book.Subtopics;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Representação administrativa de um subtópico")
public record AdminSubtopicResponseDTO(

        @Schema(description = "Identificador único do subtópico", example = "1")
        Long id,

        @Schema(description = "ID do capítulo vinculado", example = "1")
        Long chapterId,

        @Schema(description = "Título do capítulo vinculado", example = "Introdução ao Xadrez")
        String chapterTitle,

        @Schema(description = "Título do subtópico", example = "O Tabuleiro")
        String title,

        @Schema(description = "Tipo da prática do subtópico", example = "BOARD")
        SubtopicType type,

        @Schema(description = "Ordem de exibição dentro do capítulo", example = "1")
        Integer displayOrder,

        @Schema(description = "Conteúdo teórico da lição")
        String content,

        @Schema(description = "Explicação da parte prática")
        String practiceExplanation
) {
    public AdminSubtopicResponseDTO(Subtopics subtopic) {
        this(
                subtopic.getId(),
                subtopic.getChapter() != null ? subtopic.getChapter().getId() : null,
                subtopic.getChapter() != null ? subtopic.getChapter().getTitle() : null,
                subtopic.getTitle(),
                subtopic.getType(),
                subtopic.getDisplayOrder(),
                subtopic.getContent(),
                subtopic.getPracticeExplanation()
        );
    }
}
