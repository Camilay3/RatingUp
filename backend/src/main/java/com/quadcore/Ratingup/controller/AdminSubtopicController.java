package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.book.AdminSubtopicRequestDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicResponseDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicUpdateRequestDTO;
import com.quadcore.Ratingup.dto.book.SubtopicReorderRequestDTO;
import com.quadcore.Ratingup.dto.response.ApiResponse;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminSubtopicService;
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

@Tag(name = "Subtópicos (Admin)", description = "Endpoints administrativos para gerenciamento de subtópicos")
@RestController
@RequestMapping("/admin/subtopicos")
public class AdminSubtopicController {

    private final AdminSubtopicService adminSubtopicService;

    public AdminSubtopicController(AdminSubtopicService adminSubtopicService) {
        this.adminSubtopicService = adminSubtopicService;
    }

    @Operation(
            summary = "Lista os subtópicos ordenados",
            description = "Retorna todos os subtópicos ordenados por capítulo e ordem de exibição, com filtro opcional por chapterId"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subtópicos listados com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo informado no filtro não encontrado")
    })
    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminSubtopicResponseDTO>>> listSubtopics(
            @Parameter(description = "ID opcional do capítulo para filtrar os subtópicos")
            @RequestParam(required = false) Long chapterId,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Subtópicos listados com sucesso",
                        adminSubtopicService.listSubtopics(chapterId, adminLogado)));
    }

    @Operation(
            summary = "Busca um subtópico pelo ID",
            description = "Retorna os detalhes completos de um subtópico para o painel administrativo"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subtópico encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminSubtopicResponseDTO>> getSubtopicById(
            @Parameter(description = "ID do subtópico") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Subtópico encontrado",
                        adminSubtopicService.getSubtopicById(id, adminLogado)));
    }

    @Operation(
            summary = "Cria um novo subtópico",
            description = "Cadastra um novo subtópico vinculado a um capítulo com tipo e ordem de exibição"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Subtópico criado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe um subtópico com este título neste capítulo"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Ordem de exibição inválida")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<AdminSubtopicResponseDTO>> createSubtopic(
            @Valid @RequestBody AdminSubtopicRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Subtópico criado com sucesso",
                        adminSubtopicService.createSubtopic(dto, adminLogado)));
    }

    @Operation(
            summary = "Atualiza um subtópico existente",
            description = "Permite alterar título, tipo, ordem de exibição e capítulo vinculado, ajustando a ordenação e o progresso quando necessário"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subtópico atualizado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou capítulo de destino não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe um subtópico com este título no capítulo de destino"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Regra de negócio violada (ex.: ordem inválida)")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminSubtopicResponseDTO>> updateSubtopic(
            @Parameter(description = "ID do subtópico a ser atualizado") @PathVariable Long id,
            @Valid @RequestBody AdminSubtopicUpdateRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Subtópico atualizado com sucesso",
                        adminSubtopicService.updateSubtopic(id, dto, adminLogado)));
    }

    @Operation(
            summary = "Exclui um subtópico com tratamento em cascata",
            description = "Remove o subtópico e todo o conteúdo vinculado (sessões de prática, questões e opções de múltipla escolha), reorganiza a ordem restante e ajusta o progresso dos usuários"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subtópico excluído com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSubtopic(
            @Parameter(description = "ID do subtópico a ser excluído") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        adminSubtopicService.deleteSubtopic(id, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Subtópico excluído com sucesso",
                        null));
    }

    @Operation(
            summary = "Reordena os subtópicos de um capítulo em lote",
            description = "Define a nova ordem de exibição de todos os subtópicos de um capítulo a partir de uma lista ordenada de IDs"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Subtópicos reordenados com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Lista de IDs inválida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Capítulo ou subtópico não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Lista incompleta ou com IDs duplicados")
    })
    @PatchMapping("/reordenar")
    public ResponseEntity<ApiResponse<List<AdminSubtopicResponseDTO>>> reorderSubtopics(
            @Valid @RequestBody SubtopicReorderRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Subtópicos reordenados com sucesso",
                        adminSubtopicService.reorderSubtopics(dto, adminLogado)));
    }
}
