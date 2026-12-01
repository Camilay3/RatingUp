package com.quadcore.Ratingup.dto.book;

import com.quadcore.Ratingup.enums.SubtopicType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criação administrativa de um subtópico")
public record AdminSubtopicRequestDTO(

        @Schema(description = "ID do capítulo ao qual o subtópico pertence", example = "1")
        @NotNull(message = "O ID do capítulo é obrigatório")
        Long chapterId,

        @Schema(description = "Título do subtópico", example = "Movimento do Cavalo")
        @NotBlank(message = "O título do subtópico é obrigatório")
        @Size(min = 3, max = 255, message = "O título deve ter entre 3 e 255 caracteres")
        String title,

        @Schema(description = "Tipo da prática do subtópico (BOARD ou MULTIPLE_CHOICE)", example = "BOARD")
        @NotNull(message = "O tipo do subtópico é obrigatório")
        SubtopicType type,

        @Schema(description = "Ordem de exibição dentro do capítulo (opcional; se omitido, será inserido ao final)", example = "2")
        @Min(value = 1, message = "A ordem de exibição deve ser maior ou igual a 1")
        Integer displayOrder
) {
}
