package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Dados para criação de uma questão de múltipla escolha")
public record AdminQuestionRequestDTO(

        @Schema(description = "Enunciado da questão", example = "Qual é o objetivo principal de uma partida de xadrez?")
        @NotBlank(message = "O enunciado da questão é obrigatório")
        @Size(max = 5000, message = "O enunciado deve ter no máximo 5000 caracteres")
        String questionText,

        @Schema(description = "Lista opcional de opções iniciais (mínimo 2 e exatamente 1 correta quando informada)")
        @Valid
        List<AdminOptionRequestDTO> options
) {
}
