package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.game.*;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GameHistoryService;
import com.quadcore.Ratingup.service.GameService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Partidas", description = "Endpoints do modo multiplayer")
@RequestMapping("/games")
@RestController
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final GameHistoryService gameHistoryService;

    @PostMapping
    public ResponseEntity<GameStateDTO> create(
            @AuthenticationPrincipal User logged,
            @RequestBody(required = false) @Valid CreateGameRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gameService.createGame(logged.getId(), dto));
    }

    @GetMapping("/open")
    public ResponseEntity<List<GameSummaryDTO>> listOpen(@AuthenticationPrincipal User logged) {
        return ResponseEntity.ok(gameService.listOpenGames(logged.getId()));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<GameSummaryDTO>> listMine(@AuthenticationPrincipal User logged) {
        return ResponseEntity.ok(gameService.listMyGames(logged.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GameStateDTO> getState(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        return ResponseEntity.ok(gameService.getState(id, logged.getId()));
    }

    @GetMapping("/{id}/moves")
    public ResponseEntity<List<GameMoveResponseDTO>> moves(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        return ResponseEntity.ok(gameService.listMoves(id, logged.getId()));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<GameStateDTO> join(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        return ResponseEntity.ok(gameService.joinGame(id, logged.getId()));
    }

    @PostMapping("/{id}/moves")
    public ResponseEntity<GameEventDTO> move(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id,
            @RequestBody @Valid GameMoveResquestDTO dto) {
        return ResponseEntity.ok(gameService.makeMove(id, logged.getId(), dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        gameService.cancelGame(id, logged.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/resign")
    public ResponseEntity<GameEventDTO> resign(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        return ResponseEntity.ok(gameService.resign(id, logged.getId()));
    }

    @GetMapping("/ratings/me")
    public ResponseEntity<List<PlayerRatingDTO>> myRatings(@AuthenticationPrincipal User logged) {
        return ResponseEntity.ok(gameService.listMyRatings(logged.getId()));
    }

    @GetMapping("/history")
    public ResponseEntity<Page<GameHistoryItemDTO>> history(
            @AuthenticationPrincipal User logged,
            @RequestParam(required = false) TimeControlCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(gameHistoryService.getMyHistory(logged.getId(), category, page, size));
    }

    @GetMapping("/ranking")
    public ResponseEntity<Page<LeaderboardEntryDTO>> ranking(
            @RequestParam(defaultValue = "RAPID") TimeControlCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(gameHistoryService.getLeaderboard(category, page, size));
    }

    @PostMapping("/{id}/timeout")
    public ResponseEntity<GameEventDTO> timeout(
            @AuthenticationPrincipal User logged,
            @PathVariable Long id) {
        return ResponseEntity.ok(gameService.claimTimeout(id, logged.getId()));
    }
}