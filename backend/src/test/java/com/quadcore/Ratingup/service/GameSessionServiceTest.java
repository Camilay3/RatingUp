package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.dto.game.GameMoveResponseDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.GameMove;
import com.quadcore.Ratingup.repository.GameMoveRepository;
import com.quadcore.Ratingup.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameSessionServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private GameMoveRepository gameMoveRepository;

    @Mock
    private GameFinalizationService finalizationService;

    @Mock
    private GameEventPublisher publisher;

    private GameSessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new GameSessionService(
                gameRepository, gameMoveRepository, finalizationService, publisher);
    }

    @Test
    void enforcesValidAndInvalidStateTransitions() {
        assertDoesNotThrow(() -> sessionService.assertTransition(GameStatus.WAITING, GameStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> sessionService.assertTransition(GameStatus.IN_PROGRESS, GameStatus.FINISHED));

        BusinessRuleViolationException fromFinished = assertThrows(
                BusinessRuleViolationException.class,
                () -> sessionService.assertTransition(GameStatus.FINISHED, GameStatus.IN_PROGRESS));
        assertEquals("INVALID_GAME_STATE_TRANSITION", fromFinished.getErrorCode());

        assertThrows(BusinessRuleViolationException.class,
                () -> sessionService.assertTransition(GameStatus.WAITING, GameStatus.FINISHED));
        assertThrows(BusinessRuleViolationException.class,
                () -> sessionService.assertTransition(GameStatus.FINISHED, GameStatus.FINISHED));
    }

    @Test
    void createMatchedSessionAndActivateSessionInitializeInProgressGame() {
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> {
            Game g = inv.getArgument(0);
            if (g.getId() == null) g.setId(77L);
            return g;
        });

        Game matched = sessionService.createMatchedSession(1L, 2L, new TimeControlDTO(300, 2));
        assertEquals(GameStatus.IN_PROGRESS, matched.getStatus());
        assertNotNull(matched.getStartedAt());
        assertNotNull(matched.getLastMoveAt());
        assertNotEquals(matched.getWhitePlayerId(), matched.getBlackPlayerId());
        assertThrows(BusinessRuleViolationException.class,
                () -> sessionService.createMatchedSession(1L, 1L, TimeControlDTO.DEFAULT));

        Game waiting = new Game();
        waiting.setId(88L);
        waiting.setWhitePlayerId(10L);
        waiting.setStatus(GameStatus.WAITING);
        Game activated = sessionService.activateSession(waiting, 20L);
        assertEquals(GameStatus.IN_PROGRESS, activated.getStatus());
        assertNotNull(activated.getStartedAt());
        assertNotEquals(activated.getWhitePlayerId(), activated.getBlackPlayerId());
    }

    @Test
    void recordTurnAndListMovesPersistAndRestrictToParticipants() {
        Game game = new Game();
        game.setId(5L);
        game.setWhitePlayerId(1L);
        game.setBlackPlayerId(2L);
        game.setMoveNumber(4);

        when(gameMoveRepository.save(any(GameMove.class))).thenAnswer(inv -> inv.getArgument(0));

        Move move = new Move(Square.E7, Square.E8);
        GameMove saved = sessionService.recordTurn(game, 1L, Side.WHITE, move, "e7e8q", "fen", 1250L, 580_000L);

        assertEquals(5L, saved.getGameId());
        assertEquals("e7", saved.getFromSquare());
        assertEquals("e8", saved.getToSquare());
        assertEquals("q", saved.getPromotion());
        assertEquals(1250L, saved.getTimeSpentMs());
        assertEquals(580_000L, saved.getRemainingTimeMs());

        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));
        when(gameMoveRepository.findByGameIdOrderByMoveNumberAsc(5L)).thenReturn(List.of(saved));

        List<GameMoveResponseDTO> moves = sessionService.listMoves(5L, 2L);
        assertEquals(1, moves.size());
        assertEquals("e7e8q", moves.get(0).uci());

        assertThrows(UnauthorizedOperationException.class, () -> sessionService.listMoves(5L, 999L));
    }

    @Test
    void checkExpiredClocksFinishesTimedOutGamesAndPublishesTimeoutEvent() {
        Game active = new Game();
        active.setId(1L);
        active.setWhitePlayerId(10L);
        active.setBlackPlayerId(20L);
        active.setCurrentFen(new Board().getFen());
        active.setStatus(GameStatus.IN_PROGRESS);
        active.applyTimeControl(new TimeControlDTO(600, 0));
        active.setLastMoveAt(LocalDateTime.now().minusSeconds(10));

        Game expired = new Game();
        expired.setId(2L);
        expired.setWhitePlayerId(10L);
        expired.setBlackPlayerId(20L);
        expired.setCurrentFen(new Board().getFen());
        expired.setStatus(GameStatus.IN_PROGRESS);
        expired.applyTimeControl(new TimeControlDTO(60, 0));
        expired.setLastMoveAt(LocalDateTime.now().minusSeconds(90));

        when(gameRepository.findByStatus(GameStatus.IN_PROGRESS)).thenReturn(List.of(active, expired));

        int count = sessionService.checkExpiredClocks();

        assertEquals(1, count);
        verify(finalizationService, never()).finish(eq(active), any(), any());
        verify(finalizationService).finish(expired, GameResult.BLACK_WINS, GameEndReason.TIMEOUT);

        ArgumentCaptor<GameEventDTO> eventCaptor = ArgumentCaptor.forClass(GameEventDTO.class);
        verify(publisher).publish(eq(2L), eventCaptor.capture());
        assertEquals("TIMEOUT", eventCaptor.getValue().type());
    }
}
