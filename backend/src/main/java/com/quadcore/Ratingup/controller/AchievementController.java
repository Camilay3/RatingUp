package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.UpdateActiveTitleRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AchievementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(
        name = "Conquistas",
        description = "Endpoints públicos para consulta do catálogo de conquistas, progresso do usuário autenticado e expositor de outros jogadores"
)
@RestController
@RequestMapping("/achievement")
public class AchievementController {
    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @Operation(
            summary = "Lista o catálogo de conquistas disponíveis",
            description = "Retorna todas as conquistas cadastradas na plataforma com filtros opcionais por categoria e tipo de mecânica"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Catálogo de conquistas retornado com sucesso"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado")
    })
    @GetMapping
    public ResponseEntity<List<AchievementResponseDTO>> getAllAchievements(
            @Parameter(description = "Filtra conquistas pela categoria de domínio (THEORETICAL, TACTICAL, CONSISTENCY)")
            @RequestParam(required = false) AchievementCategory category,
            @Parameter(description = "Filtra conquistas pelo tipo de mecânica (ONE_SHOT, INCREMENTAL, MILESTONE)")
            @RequestParam(required = false) AchievementType type
    ) {
        return ResponseEntity.ok(achievementService.listAchievements(category, type));
    }

    @Operation(
            summary = "Consulta uma conquista pelo código",
            description = "Retorna os detalhes de uma conquista específica do catálogo pelo seu código único"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conquista encontrada com sucesso"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado"),
            @ApiResponse(responseCode = "404", description = "Conquista não encontrada")
    })
    @GetMapping("/{code}")
    public ResponseEntity<AchievementResponseDTO> getAchievementByCode(
            @Parameter(description = "Código único da conquista (ex: FIRST_LOGIN, COMPLETE_10_LESSONS)")
            @PathVariable String code
    ) {
        return ResponseEntity.ok(achievementService.getAchievementByCode(code));
    }

    @Operation(
            summary = "Lista as conquistas e o progresso do usuário autenticado",
            description = "Retorna o progresso granular do usuário logado no momento, com filtros opcionais por status de conclusão e categoria"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Progresso de conquistas do usuário autenticado retornado com sucesso"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado")
    })
    @GetMapping("/me")
    public ResponseEntity<List<UserAchievementResponseDTO>> getMyUserAchievement(
            @Parameter(hidden = true) @AuthenticationPrincipal User user,
            @Parameter(description = "Quando true, retorna apenas conquistas já desbloqueadas pelo usuário")
            @RequestParam(required = false, defaultValue = "false") boolean onlyCompleted,
            @Parameter(description = "Filtra o progresso pela categoria de domínio")
            @RequestParam(required = false) AchievementCategory category
    ) {
        if (user == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(achievementService.getUserAchievements(user.getId(), onlyCompleted, category));
    }

    @Operation(
            summary = "Lista os títulos desbloqueados pelo usuário autenticado",
            description = "Retorna apenas os títulos de conquistas já concluídas pelo usuário logado (incluindo o título inicial padrão)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Títulos desbloqueados retornados com sucesso"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado")
    })
    @GetMapping("/me/titles")
    public ResponseEntity<List<String>> getMyUnlockedTitles(
            @Parameter(hidden = true) @AuthenticationPrincipal User user
    ) {
        if (user == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(achievementService.getUnlockedTitles(user.getId()));
    }

    @Operation(
            summary = "Atualiza o título ativo do usuário autenticado",
            description = "Define o título exibido no perfil e nas partidas multiplayer dentre os títulos já desbloqueados pelo usuário"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Título atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Título inválido"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado"),
            @ApiResponse(responseCode = "422", description = "Título ainda não desbloqueado pelo usuário")
    })
    @PatchMapping("/me/title")
    public ResponseEntity<ProfileResponseDTO> updateMyActiveTitle(
            @Parameter(hidden = true) @AuthenticationPrincipal User user,
            @Valid @RequestBody UpdateActiveTitleRequestDTO dto
    ) {
        if (user == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(achievementService.updateActiveTitle(user.getId(), dto.title()));
    }

    @Operation(
            summary = "Consulta o expositor de conquistas de outro usuário",
            description = "Sub-endpoint observacional para visualizar o expositor de conquistas de um terceiro; por padrão exibe apenas conquistas desbloqueadas"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conquistas do usuário consultado retornadas com sucesso"),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado"),
            @ApiResponse(responseCode = "404", description = "Usuário consultado não encontrado")
    })
    @GetMapping("/users/{userId}")
    public ResponseEntity<List<UserAchievementResponseDTO>> getOtherUserAchievement(
            @Parameter(description = "ID do usuário consultado")
            @PathVariable Long userId,
            @Parameter(description = "Quando true (padrão), exibe apenas conquistas já desbloqueadas no expositor público")
            @RequestParam(required = false, defaultValue = "true") boolean onlyCompleted,
            @Parameter(description = "Filtra o expositor pela categoria de domínio")
            @RequestParam(required = false) AchievementCategory category
    ) {
        return ResponseEntity.ok(achievementService.getOtherUserAchievements(userId, onlyCompleted, category));
    }
}
