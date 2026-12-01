package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Representação administrativa completa de uma questão de múltipla escolha")
public record AdminQuestionResponseDTO(

        @Schema(description = "ID da questão", example = "5")
        Long id,

        @Schema(description = "ID do subtópico vinculado", example = "10")
        Long subtopicId,

        @Schema(description = "Enunciado da questão")
        String questionText,

        @Schema(description = "Opções de resposta ordenadas")
        List<AdminOptionResponseDTO> options
) {
}
