package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para cadastro ou atualização da posição de tabuleiro de uma lição")
public record BoardContentRequestDTO(

        @Schema(description = "Posição inicial do tabuleiro no formato FEN", example = "7k/8/8/8/3P4/8/8/K7 w - - 0 1")
        @NotBlank(message = "O FEN inicial é obrigatório")
        @Size(max = 100, message = "O FEN inicial deve ter no máximo 100 caracteres")
        String initialFen,

        @Schema(description = "Sequência de movimentos da solução separados por vírgula", example = "d4d5")
        @NotBlank(message = "Os movimentos de solução são obrigatórios")
        @Size(max = 500, message = "Os movimentos de solução devem ter no máximo 500 caracteres")
        String solutionMoves,

        @Schema(description = "Sequência opcional de respostas do oponente separadas por vírgula", example = "e7e5")
        @Size(max = 255, message = "Os movimentos do oponente devem ter no máximo 255 caracteres")
        String opponentMoves,

        @Schema(description = "Explicação exibida na atividade prática do tabuleiro")
        @Size(max = 5000, message = "A explicação da prática deve ter no máximo 5000 caracteres")
        String practiceExplanation
) {
}
