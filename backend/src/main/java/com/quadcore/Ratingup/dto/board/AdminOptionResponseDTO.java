package com.quadcore.Ratingup.dto.board;

import com.quadcore.Ratingup.model.board.MultipleChoiceOption;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Representação administrativa de uma opção de múltipla escolha")
public record AdminOptionResponseDTO(

        @Schema(description = "ID da opção", example = "1")
        Long id,

        @Schema(description = "ID da questão vinculada", example = "5")
        Long questionId,

        @Schema(description = "Texto da opção", example = "Colocar o rei adversário em xeque-mate.")
        String optionText,

        @Schema(description = "Indica se a opção é a resposta correta", example = "true")
        Boolean isCorrect
) {
    public AdminOptionResponseDTO(MultipleChoiceOption option) {
        this(
                option.getId(),
                option.getQuestion() != null ? option.getQuestion().getId() : null,
                option.getOptionText(),
                option.getIsCorrect()
        );
    }
}
