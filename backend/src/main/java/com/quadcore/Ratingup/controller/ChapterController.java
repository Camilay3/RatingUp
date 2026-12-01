package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.book.ChapterReorderRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterResponseDTO;
import com.quadcore.Ratingup.dto.book.ChapterUpdateRequestDTO;
import com.quadcore.Ratingup.dto.response.ApiResponse;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.ChapterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Capítulos (Admin)", description = "Endpoints administrativos para gerenciamento de capítulos")
@RestController
@RequestMapping("/admin/capitulos")
public class ChapterController {

    private final ChapterService chapterService;

    public ChapterController(ChapterService chapterService) {
        this.chapterService = chapterService;
    }

    @Operation(
            summary = "Lista todos os capítulos ordenados",
            description = "Retorna todos os capítulos cadastrados ordenados pelo displayOrder, com contagem de subtópicos"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Capítulos listados com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores")
    })
    @GetMapping
    public ResponseEntity<ApiResponse<List<ChapterResponseDTO>>> listChapters(
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Capítulos listados com sucesso",
                        chapterService.listChapters(adminLogado)));
    }

    @Operation(
            summary = "Busca um capítulo pelo ID",
            description = "Retorna os detalhes de um capítulo específico para o painel administrativo"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Capítulo encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ChapterResponseDTO>> getChapterById(
            @Parameter(description = "ID do capítulo") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Capítulo encontrado",
                        chapterService.getChapterById(id, adminLogado)));
    }

    @Operation(
            summary = "Cria um novo capítulo",
            description = "Cadastra um novo capítulo com título, descrição opcional e ordem de exibição"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Capítulo criado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe um capítulo com este título"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Ordem de exibição inválida")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<ChapterResponseDTO>> createChapter(
            @Valid @RequestBody ChapterRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Capítulo criado com sucesso",
                        chapterService.createChapter(dto, adminLogado)));
    }

    @Operation(
            summary = "Atualiza um capítulo existente",
            description = "Permite alterar título, descrição e ordem de exibição de um capítulo, ajustando a ordenação dos demais"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Capítulo atualizado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe um capítulo com este título"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Regra de negócio violada (ex.: ordem inválida)")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ChapterResponseDTO>> updateChapter(
            @Parameter(description = "ID do capítulo a ser atualizado") @PathVariable Long id,
            @Valid @RequestBody ChapterUpdateRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Capítulo atualizado com sucesso",
                        chapterService.updateChapter(id, dto, adminLogado)));
    }

    @Operation(
            summary = "Exclui um capítulo",
            description = "Remove um capítulo do sistema caso não possua subtópicos vinculados e reorganiza a ordem dos capítulos restantes"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Capítulo excluído com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Capítulo possui subtópicos vinculados")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteChapter(
            @Parameter(description = "ID do capítulo a ser excluído") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        chapterService.deleteChapter(id, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Capítulo excluído com sucesso",
                        null));
    }

    @Operation(
            summary = "Reordena os capítulos em lote",
            description = "Define a nova ordem de exibição de todos os capítulos cadastrados a partir de uma lista ordenada de IDs"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Capítulos reordenados com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Lista de IDs inválida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Um ou mais capítulos não encontrados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Lista incompleta ou com IDs duplicados")
    })
    @PatchMapping("/reordenar")
    public ResponseEntity<ApiResponse<List<ChapterResponseDTO>>> reorderChapters(
            @Valid @RequestBody ChapterReorderRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Capítulos reordenados com sucesso",
                        chapterService.reorderChapters(dto, adminLogado)));
    }
}
