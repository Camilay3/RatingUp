package com.quadcore.Ratingup.dto.board;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Dados para atualização do conteúdo teórico de uma lição")
public record LessonTextContentRequestDTO(

        @Schema(description = "Conteúdo teórico em HTML ou texto da lição", example = "<h2>O Movimento do Peão</h2><p>O peão avança uma casa...</p>")
        @NotBlank(message = "O conteúdo da lição é obrigatório")
        String content
) {
}
