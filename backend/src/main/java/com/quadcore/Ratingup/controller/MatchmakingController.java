package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.game.MatchmakingJoinRequestDTO;
import com.quadcore.Ratingup.dto.game.MatchmakingQueueResponseDTO;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.MatchmakingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Matchmaking", description = "Fila automática de emparelhamento multiplayer")
@RequestMapping("/games/matchmaking")
@RestController
@RequiredArgsConstructor
public class MatchmakingController {

    private final MatchmakingService matchmakingService;

    @Operation(summary = "Entra na fila de matchmaking ou realiza emparelhamento imediato")
    @PostMapping("/join")
    public ResponseEntity<MatchmakingQueueResponseDTO> join(
            @AuthenticationPrincipal User logged,
            @RequestBody(required = false) @Valid MatchmakingJoinRequestDTO dto) {
        return ResponseEntity.ok(matchmakingService.joinQueue(logged.getId(), dto));
    }

    @Operation(summary = "Sai da fila de matchmaking")
    @DeleteMapping("/leave")
    public ResponseEntity<Void> leave(@AuthenticationPrincipal User logged) {
        matchmakingService.leaveQueue(logged.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Consulta o status atual do jogador na fila de matchmaking")
    @GetMapping("/status")
    public ResponseEntity<MatchmakingQueueResponseDTO> status(@AuthenticationPrincipal User logged) {
        return matchmakingService.getQueueStatus(logged.getId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
