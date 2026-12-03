package com.quadcore.Ratingup.dto.book;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criação de um novo capítulo")
public record ChapterRequestDTO(

        @Schema(description = "Título do capítulo", example = "Estratégias Avançadas")
        @NotBlank(message = "O título do capítulo é obrigatório")
        @Size(min = 3, max = 255, message = "O título deve ter entre 3 e 255 caracteres")
        String title,

        @Schema(description = "Descrição do conteúdo do capítulo", example = "Explora conceitos avançados de meio-jogo e estrutura de peões.")
        @Size(max = 2000, message = "A descrição deve ter no máximo 2000 caracteres")
        String description,

        @Schema(description = "Ordem de exibição do capítulo (opcional; se omitido, será inserido ao final)", example = "10")
        @Min(value = 1, message = "A ordem de exibição deve ser maior ou igual a 1")
        Integer displayOrder
) {
}
