package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criação de uma opção de resposta")
public record AdminOptionRequestDTO(

        @Schema(description = "Texto da alternativa", example = "Colocar o rei adversário em xeque-mate.")
        @NotBlank(message = "O texto da opção é obrigatório")
        @Size(max = 255, message = "O texto da opção deve ter no máximo 255 caracteres")
        String optionText,

        @Schema(description = "Indica se esta alternativa é a correta", example = "true")
        @NotNull(message = "A indicação de resposta correta é obrigatória")
        Boolean isCorrect
) {
}
