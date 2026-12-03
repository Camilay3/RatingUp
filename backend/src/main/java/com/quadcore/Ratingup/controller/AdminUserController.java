package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.profile.AdminUserBlockRequestDTO;
import com.quadcore.Ratingup.dto.profile.AdminUserRoleUpdateDTO;
import com.quadcore.Ratingup.dto.profile.AdminUserUpdateRequestDTO;
import com.quadcore.Ratingup.dto.profile.ProfileRequestDTO;
import com.quadcore.Ratingup.dto.response.ApiResponse;
import com.quadcore.Ratingup.mapper.UserMapper;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Administrador", description = "Endpoints administrativos para gerenciamento de usuários")
@RestController
@RequestMapping("/admin")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @Operation(
            summary = "Lista todas as contas registradas no banco",
            description = "Retorna todos os usuários cadastrados na plataforma, incluindo status de ativação e bloqueio"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de usuários retornada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores")
    })
    @GetMapping("/contas/listar")
    public ResponseEntity<ApiResponse<?>> listUsers() {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Usuários listados",
                        adminUserService.listUsers()));
    }

    @Operation(
            summary = "Busca um usuário pelo id",
            description = "Retorna os detalhes completos de um usuário específico pelo seu identificador"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usuário encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado")
    })
    @GetMapping("/contas/buscar/{id}")
    public ResponseEntity<ApiResponse<?>> serarchUserById(
            @Parameter(description = "ID do usuário") @PathVariable Long id) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Perfil encontrado",
                        UserMapper.toResponseDTO(adminUserService.searchUserById(id))));
    }

    @Operation(
            summary = "Cadastra um usuário admin",
            description = "Cria uma nova conta com permissão de administrador"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Administrador cadastrado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Erro de validação na senha")
    })
    @PostMapping("/cadastro")
    public ResponseEntity<ApiResponse<?>> registerAdminUser(@Valid @RequestBody ProfileRequestDTO dto) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                                "Usuário cadastrado com sucesso",
                                UserMapper.toResponseDTO(adminUserService.registerAdminUser(UserMapper.toEntity(dto)))));
    }

    @Operation(
            summary = "Retorna os dados do usuário admin",
            description = "Retorna os dados do administrador autenticado na sessão atual"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Dados do administrador retornados com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores")
    })
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<?>> showUserAdmin(@AuthenticationPrincipal User adminLogado) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Administrador encontrado",
                        UserMapper.toResponseDTO(adminLogado)));
    }

    @Operation(
            summary = "Atualiza os dados de um usuário",
            description = "Permite ao administrador atualizar nome, nickname, email e telefone de um usuário"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usuário atualizado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Dados de entrada inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email, nickname ou telefone já cadastrado")
    })
    @PutMapping("/contas/{id}")
    public ResponseEntity<ApiResponse<?>> updateUser(
            @Parameter(description = "ID do usuário a ser atualizado") @PathVariable Long id,
            @Valid @RequestBody AdminUserUpdateRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        User updatedUser = adminUserService.updateUser(id, dto, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Usuário atualizado com sucesso",
                        UserMapper.toResponseDTO(updatedUser)));
    }

    @Operation(
            summary = "Desativa um usuário (soft delete)",
            description = "Realiza a desativação lógica (soft delete) da conta do usuário preservando seu histórico"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usuário desativado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Violação de regra de negócio (ex.: tentar desativar a própria conta ou usuário já desativado)")
    })
    @DeleteMapping("/contas/{id}")
    public ResponseEntity<ApiResponse<?>> deactivateUser(
            @Parameter(description = "ID do usuário a ser desativado") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        User deactivatedUser = adminUserService.deactivateUser(id, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Usuário desativado com sucesso",
                        UserMapper.toResponseDTO(deactivatedUser)));
    }

    @Operation(
            summary = "Reativa um usuário desativado",
            description = "Reativa uma conta previamente desativada por soft delete"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usuário reativado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Usuário já está ativo")
    })
    @PatchMapping("/contas/{id}/reativar")
    public ResponseEntity<ApiResponse<?>> reactivateUser(
            @Parameter(description = "ID do usuário a ser reativado") @PathVariable Long id,
            @AuthenticationPrincipal User adminLogado) {
        User reactivatedUser = adminUserService.reactivateUser(id, adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Usuário reativado com sucesso",
                        UserMapper.toResponseDTO(reactivatedUser)));
    }

    @Operation(
            summary = "Altera a permissão (role) de um usuário",
            description = "Altera o perfil de acesso de um usuário ativo entre USER e ADMIN"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Permissão do usuário atualizada com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Role inválida ou ausente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Violação de regra de negócio (ex.: alterar a própria permissão ou usuário desativado)")
    })
    @PatchMapping("/contas/{id}/role")
    public ResponseEntity<ApiResponse<?>> updateUserRole(
            @Parameter(description = "ID do usuário") @PathVariable Long id,
            @Valid @RequestBody AdminUserRoleUpdateDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        User updatedUser = adminUserService.updateUserRole(id, dto.role(), adminLogado);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Permissão do usuário atualizada com sucesso",
                        UserMapper.toResponseDTO(updatedUser)));
    }

    @Operation(
            summary = "Bloqueia ou desbloqueia um usuário",
            description = "Atualiza o status de bloqueio de um usuário ativo, impedindo ou restaurando o acesso à plataforma"
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Status de bloqueio atualizado com sucesso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Status de bloqueio ausente ou inválido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acesso permitido apenas para administradores"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Usuário não encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Violação de regra de negócio (ex.: bloquear a própria conta ou usuário desativado)")
    })
    @PatchMapping("/contas/{id}/bloqueio")
    public ResponseEntity<ApiResponse<?>> updateUserBlockStatus(
            @Parameter(description = "ID do usuário") @PathVariable Long id,
            @Valid @RequestBody AdminUserBlockRequestDTO dto,
            @AuthenticationPrincipal User adminLogado) {
        User updatedUser = adminUserService.updateUserBlockStatus(id, dto.blocked(), adminLogado);
        String message = Boolean.TRUE.equals(dto.blocked())
                ? "Usuário bloqueado com sucesso"
                : "Usuário desbloqueado com sucesso";
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        message,
                        UserMapper.toResponseDTO(updatedUser)));
    }
}
