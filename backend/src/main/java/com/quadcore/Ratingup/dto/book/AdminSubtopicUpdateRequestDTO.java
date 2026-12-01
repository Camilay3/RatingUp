package com.quadcore.Ratingup.dto.book;

import com.quadcore.Ratingup.enums.SubtopicType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para atualização administrativa de um subtópico")
public record AdminSubtopicUpdateRequestDTO(

        @Schema(description = "Novo título do subtópico", example = "Movimento e Captura do Cavalo")
        @Size(min = 3, max = 255, message = "O título deve ter entre 3 e 255 caracteres")
        String title,

        @Schema(description = "Novo tipo do subtópico (BOARD ou MULTIPLE_CHOICE)", example = "MULTIPLE_CHOICE")
        SubtopicType type,

        @Schema(description = "Nova ordem de exibição dentro do capítulo", example = "1")
        @Min(value = 1, message = "A ordem de exibição deve ser maior ou igual a 1")
        Integer displayOrder,

        @Schema(description = "ID do novo capítulo vinculado (quando houver movimentação entre capítulos)", example = "2")
        Long chapterId
) {
}
