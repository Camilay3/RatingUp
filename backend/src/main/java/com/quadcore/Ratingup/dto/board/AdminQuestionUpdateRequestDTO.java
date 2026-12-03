package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para atualização do enunciado de uma questão")
public record AdminQuestionUpdateRequestDTO(

        @Schema(description = "Novo enunciado da questão", example = "Qual alternativa descreve o xeque-mate?")
        @NotBlank(message = "O enunciado da questão é obrigatório")
        @Size(max = 5000, message = "O enunciado deve ter no máximo 5000 caracteres")
        String questionText
) {
}
