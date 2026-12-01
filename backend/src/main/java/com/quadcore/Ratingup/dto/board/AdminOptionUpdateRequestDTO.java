package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para atualização de uma opção de resposta")
public record AdminOptionUpdateRequestDTO(

        @Schema(description = "Novo texto da alternativa", example = "Capturar todas as peças adversárias.")
        @Size(max = 255, message = "O texto da opção deve ter no máximo 255 caracteres")
        String optionText,

        @Schema(description = "Define se esta alternativa é a correta", example = "false")
        Boolean isCorrect
) {
}
