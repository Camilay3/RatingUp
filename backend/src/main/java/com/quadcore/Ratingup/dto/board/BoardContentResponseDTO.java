package com.quadcore.Ratingup.dto.board;

import com.quadcore.Ratingup.model.book.Subtopics;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Configuração de posição de tabuleiro vinculada a uma lição")
public record BoardContentResponseDTO(

        @Schema(description = "ID do subtópico da lição", example = "10")
        Long subtopicId,

        @Schema(description = "Posição inicial no formato FEN", example = "7k/8/8/8/3P4/8/8/K7 w - - 0 1")
        String initialFen,

        @Schema(description = "Movimentos corretos separados por vírgula", example = "d4d5")
        String solutionMoves,

        @Schema(description = "Movimentos automáticos do oponente separados por vírgula", example = "e7e5")
        String opponentMoves,

        @Schema(description = "Explicação da atividade prática")
        String practiceExplanation
) {
    public BoardContentResponseDTO(Subtopics subtopic) {
        this(
                subtopic.getId(),
                subtopic.getInitialFen(),
                subtopic.getSolutionMoves(),
                subtopic.getOpponentMoves(),
                subtopic.getPracticeExplanation()
        );
    }
}
