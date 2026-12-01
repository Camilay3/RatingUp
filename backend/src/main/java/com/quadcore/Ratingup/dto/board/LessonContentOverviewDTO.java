package com.quadcore.Ratingup.dto.board;

import com.quadcore.Ratingup.enums.SubtopicType;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Visão completa do conteúdo administrativo de uma lição")
public record LessonContentOverviewDTO(

        @Schema(description = "ID do subtópico", example = "10")
        Long subtopicId,

        @Schema(description = "Título do subtópico", example = "Movimento do peão")
        String title,

        @Schema(description = "Tipo da prática (BOARD ou MULTIPLE_CHOICE)", example = "BOARD")
        SubtopicType type,

        @Schema(description = "Conteúdo teórico da lição")
        String content,

        @Schema(description = "Configuração do tabuleiro quando aplicável")
        BoardContentResponseDTO board,

        @Schema(description = "Configuração da questão de múltipla escolha quando aplicável")
        AdminQuestionResponseDTO question
) {
}
