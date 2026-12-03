package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.board.AdminOptionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentResponseDTO;
import com.quadcore.Ratingup.dto.board.LessonContentOverviewDTO;
import com.quadcore.Ratingup.dto.board.LessonTextContentRequestDTO;
import com.quadcore.Ratingup.dto.response.ApiResponse;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminLessonContentService;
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

@Tag(name = "Conteúdo das Lições (Admin)", description = "Endpoints administrativos para gerenciar texto, tabuleiros, questões e opções de cada lição")
@RestController
@RequestMapping("/admin/licoes")
public class AdminLessonContentController {

    private final AdminLessonContentService adminLessonContentService;

    public AdminLessonContentController(AdminLessonContentService adminLessonContentService) {
        this.adminLessonContentService = adminLessonContentService;
    }

    // --- VISÃO GERAL E CONTEÚDO TEÓRICO ---

    @Operation(
            summary = "Obtém o conteúdo completo da lição",
            description = "Retorna o conteúdo teórico e, conforme o tipo da lição, a configuração do tabuleiro ou a questão com suas opções"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conteúdo da lição retornado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado")
    })
    @GetMapping("/{subtopicId}")
    public ResponseEntity<ApiResponse<LessonContentOverviewDTO>> getLessonContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Conteúdo da lição encontrado",
                        adminLessonContentService.getLessonContent(subtopicId, adminLogado)));
    }

    @Operation(
            summary = "Atualiza o conteúdo teórico da lição",
            description = "Define ou atualiza o texto/HTML teórico exibido na página do subtópico"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conteúdo teórico atualizado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado")
    })
    @PutMapping("/{subtopicId}/conteudo")
    public ResponseEntity<ApiResponse<LessonContentOverviewDTO>> updateLessonTextContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Valid @RequestBody LessonTextContentRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Conteúdo teórico atualizado com sucesso",
                        adminLessonContentService.updateLessonTextContent(subtopicId, dto, adminLogado)));
    }

    // --- POSIÇÕES DE TABULEIRO ---

    @Operation(
            summary = "Busca a posição de tabuleiro da lição",
            description = "Retorna FEN inicial, sequência de solução, lances do oponente e explicação da prática"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Posição de tabuleiro encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou posição de tabuleiro não encontrada")
    })
    @GetMapping("/{subtopicId}/tabuleiros")
    public ResponseEntity<ApiResponse<BoardContentResponseDTO>> getBoardContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Posição de tabuleiro encontrada",
                        adminLessonContentService.getBoardContent(subtopicId, adminLogado)));
    }

    @Operation(
            summary = "Cadastra a posição de tabuleiro da lição",
            description = "Configura FEN inicial, lances da solução, lances do oponente e explicação prática validando a legalidade via chesslib"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Posição de tabuleiro cadastrada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "O subtópico já possui posição de tabuleiro configurada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "FEN ou sequência de movimentos inválida")
    })
    @PostMapping("/{subtopicId}/tabuleiros")
    public ResponseEntity<ApiResponse<BoardContentResponseDTO>> createBoardContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Valid @RequestBody BoardContentRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Posição de tabuleiro cadastrada com sucesso",
                        adminLessonContentService.createBoardContent(subtopicId, dto, adminLogado)));
    }

    @Operation(
            summary = "Atualiza a posição de tabuleiro da lição",
            description = "Atualiza FEN, movimentos e explicação da prática, validando os lances e limpando sessões antigas"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Posição de tabuleiro atualizada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou posição de tabuleiro não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "FEN ou sequência de movimentos inválida")
    })
    @PutMapping("/{subtopicId}/tabuleiros")
    public ResponseEntity<ApiResponse<BoardContentResponseDTO>> updateBoardContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Valid @RequestBody BoardContentRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Posição de tabuleiro atualizada com sucesso",
                        adminLessonContentService.updateBoardContent(subtopicId, dto, adminLogado)));
    }

    @Operation(
            summary = "Remove a posição de tabuleiro da lição",
            description = "Limpa a configuração do tabuleiro e exclui sessões de prática associadas ao subtópico"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Posição de tabuleiro removida com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou posição de tabuleiro não encontrada")
    })
    @DeleteMapping("/{subtopicId}/tabuleiros")
    public ResponseEntity<ApiResponse<Void>> deleteBoardContent(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @AuthenticationPrincipal User adminLogado) {
        adminLessonContentService.deleteBoardContent(subtopicId, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Posição de tabuleiro removida com sucesso",
                        null));
    }

    // --- QUESTÕES DE MÚLTIPLA ESCOLHA ---

    @Operation(
            summary = "Busca a questão de múltipla escolha da lição",
            description = "Retorna o enunciado da questão e todas as opções com indicação da resposta correta"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Questão encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou questão não encontrada")
    })
    @GetMapping("/{subtopicId}/questoes")
    public ResponseEntity<ApiResponse<AdminQuestionResponseDTO>> getQuestion(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Questão encontrada",
                        adminLessonContentService.getQuestion(subtopicId, adminLogado)));
    }

    @Operation(
            summary = "Cria uma questão de múltipla escolha para a lição",
            description = "Cria o enunciado e opcionalmente suas alternativas iniciais (mínimo 2 e exatamente 1 correta)"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Questão criada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "O subtópico já possui uma questão cadastrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Regra de negócio violada (tipo inválido ou opções inválidas)")
    })
    @PostMapping("/{subtopicId}/questoes")
    public ResponseEntity<ApiResponse<AdminQuestionResponseDTO>> createQuestion(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Valid @RequestBody AdminQuestionRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Questão criada com sucesso",
                        adminLessonContentService.createQuestion(subtopicId, dto, adminLogado)));
    }

    @Operation(
            summary = "Atualiza o enunciado de uma questão",
            description = "Altera o enunciado da questão vinculada ao subtópico"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Questão atualizada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou questão não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Questão não pertence ao subtópico")
    })
    @PutMapping("/{subtopicId}/questoes/{questionId}")
    public ResponseEntity<ApiResponse<AdminQuestionResponseDTO>> updateQuestion(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @Valid @RequestBody AdminQuestionUpdateRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Questão atualizada com sucesso",
                        adminLessonContentService.updateQuestion(subtopicId, questionId, dto, adminLogado)));
    }

    @Operation(
            summary = "Exclui uma questão de múltipla escolha",
            description = "Remove a questão e todas as suas opções de resposta em cascata"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Questão excluída com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou questão não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Questão não pertence ao subtópico")
    })
    @DeleteMapping("/{subtopicId}/questoes/{questionId}")
    public ResponseEntity<ApiResponse<Void>> deleteQuestion(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @AuthenticationPrincipal User adminLogado) {
        adminLessonContentService.deleteQuestion(subtopicId, questionId, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Questão excluída com sucesso",
                        null));
    }

    // --- OPÇÕES DE RESPOSTA ---

    @Operation(
            summary = "Lista as opções de resposta de uma questão",
            description = "Retorna todas as opções cadastradas para a questão em ordem de criação"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Opções listadas com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou questão não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Questão não pertence ao subtópico")
    })
    @GetMapping("/{subtopicId}/questoes/{questionId}/opcoes")
    public ResponseEntity<ApiResponse<List<AdminOptionResponseDTO>>> listOptions(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Opções listadas com sucesso",
                        adminLessonContentService.listOptions(subtopicId, questionId, adminLogado)));
    }

    @Operation(
            summary = "Adiciona uma opção de resposta à questão",
            description = "Cria uma nova alternativa garantindo unicidade de texto e apenas uma opção correta por questão"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Opção criada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico ou questão não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe uma opção com este texto"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Questão já possui uma opção correta ou não pertence ao subtópico")
    })
    @PostMapping("/{subtopicId}/questoes/{questionId}/opcoes")
    public ResponseEntity<ApiResponse<AdminOptionResponseDTO>> createOption(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @Valid @RequestBody AdminOptionRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Opção criada com sucesso",
                        adminLessonContentService.createOption(subtopicId, questionId, dto, adminLogado)));
    }

    @Operation(
            summary = "Atualiza uma opção de resposta",
            description = "Altera o texto e/ou indicação de resposta correta garantindo unicidade e integridade da questão"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Opção atualizada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico, questão ou opção não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Já existe uma opção com este texto"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Violação de regra de integridade")
    })
    @PutMapping("/{subtopicId}/questoes/{questionId}/opcoes/{optionId}")
    public ResponseEntity<ApiResponse<AdminOptionResponseDTO>> updateOption(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @Parameter(description = "ID da opção") @PathVariable Long optionId,
            @Valid @RequestBody AdminOptionUpdateRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Opção atualizada com sucesso",
                        adminLessonContentService.updateOption(
                                subtopicId, questionId, optionId, dto, adminLogado)));
    }

    @Operation(
            summary = "Exclui uma opção de resposta",
            description = "Remove uma opção garantindo que a questão mantenha ao menos 2 opções e não fique sem alternativa correta"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Opção excluída com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Subtópico, questão ou opção não encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Não é possível excluir opção correta ou deixar questão com menos de 2 opções")
    })
    @DeleteMapping("/{subtopicId}/questoes/{questionId}/opcoes/{optionId}")
    public ResponseEntity<ApiResponse<Void>> deleteOption(
            @Parameter(description = "ID do subtópico da lição") @PathVariable Long subtopicId,
            @Parameter(description = "ID da questão") @PathVariable Long questionId,
            @Parameter(description = "ID da opção") @PathVariable Long optionId,
            @AuthenticationPrincipal User adminLogado) {
        adminLessonContentService.deleteOption(subtopicId, questionId, optionId, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Opção excluída com sucesso",
                        null));
    }
}
