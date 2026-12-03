package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.dto.game.GameMoveResquestDTO;
import com.quadcore.Ratingup.dto.game.GameStateDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.GameMove;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.GameMoveRepository;
import com.quadcore.Ratingup.repository.GameRepository;
import com.quadcore.Ratingup.repository.PlayerRatingRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class GameServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PlayerRatingRepository playerRatingRepository;

    @Mock
    private GameFinalizationService finalizationService;

    @Mock
    private GameMoveRepository gameMoveRepository;

    @Mock
    private GameEventPublisher publisher;

    @Mock
    private org.springframework.context.ApplicationEventPublisher applicationEventPublisher;

    private GameSessionService sessionService;
    private GameService gameService;

    @BeforeEach
    void setUp() {
        sessionService = new GameSessionService(
                gameRepository, gameMoveRepository, finalizationService, publisher);
        gameService = new GameService(
                gameRepository, userRepository, playerRatingRepository,
                finalizationService, sessionService, publisher, applicationEventPublisher);
    }

    private Game inProgressGame(Long id, String fen, int moveNumber, int initialSec) {
        Game g = new Game();
        g.setId(id);
        g.setWhitePlayerId(1L);
        g.setBlackPlayerId(2L);
        g.setCurrentFen(fen);
        g.setMoveNumber(moveNumber);
        g.setStatus(GameStatus.IN_PROGRESS);
        g.applyTimeControl(new TimeControlDTO(initialSec, 0));
        g.setStartedAt(LocalDateTime.now().minusSeconds(10));
        g.setLastMoveAt(LocalDateTime.now().minusSeconds(2));
        return g;
    }

    @Test
    void enforcesTurnAlternationAndLegalMoveValidationAndRecordsTurns() {
        Game game = inProgressGame(10L, new Board().getFen(), 0, 600);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
        when(gameMoveRepository.save(any(GameMove.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        // Jogada ilegal das brancas
        BusinessRuleViolationException illegal = assertThrows(BusinessRuleViolationException.class,
                () -> gameService.makeMove(10L, 1L, new GameMoveResquestDTO("e2", "e5", null)));
        assertEquals("ILLEGAL_MOVE", illegal.getErrorCode());

        // Jogada legal das brancas (1. e4)
        GameEventDTO whiteMove = gameService.makeMove(10L, 1L, new GameMoveResquestDTO("e2", "e4", null));
        assertEquals("MOVE", whiteMove.type());
        assertEquals("BLACK", whiteMove.turn());
        assertEquals(1, game.getMoveNumber());
        verify(gameMoveRepository, times(1)).save(any(GameMove.class));

        // Tentativa dupla das brancas deve ser bloqueada
        BusinessRuleViolationException notYourTurn = assertThrows(BusinessRuleViolationException.class,
                () -> gameService.makeMove(10L, 1L, new GameMoveResquestDTO("d2", "d4", null)));
        assertEquals("NOT_YOUR_TURN", notYourTurn.getErrorCode());

        // Jogada legal das pretas (1... e5)
        GameEventDTO blackMove = gameService.makeMove(10L, 2L, new GameMoveResquestDTO("e7", "e5", null));
        assertEquals("WHITE", blackMove.turn());
        assertEquals(2, game.getMoveNumber());
        verify(gameMoveRepository, times(2)).save(any(GameMove.class));
        verify(publisher, times(2)).publish(eq(10L), any(GameEventDTO.class));
    }

    @Test
    void detectsCheckmateAndStalemateDrawAndFinalizesGame() {
        // Mate do Pastor em 1 lance (Qh5xf7#)
        Game mateGame = inProgressGame(20L,
                "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", 6, 600);
        when(gameRepository.findById(20L)).thenReturn(Optional.of(mateGame));
        when(gameMoveRepository.save(any(GameMove.class))).thenAnswer(inv -> inv.getArgument(0));

        GameEventDTO mateEvent = gameService.makeMove(20L, 1L, new GameMoveResquestDTO("h5", "f7", null));
        assertEquals(BoardStatus.CHECKMATE, mateEvent.boardStatus());
        verify(finalizationService).finish(mateGame, GameResult.WHITE_WINS, GameEndReason.CHECKMATE);

        // Afogamento em 1 lance (Qg2-g6)
        Game drawGame = inProgressGame(21L, "7k/5K2/8/8/8/8/6Q1/8 w - - 0 1", 20, 600);
        when(gameRepository.findById(21L)).thenReturn(Optional.of(drawGame));

        GameEventDTO drawEvent = gameService.makeMove(21L, 1L, new GameMoveResquestDTO("g2", "g6", null));
        assertEquals(BoardStatus.DRAW, drawEvent.boardStatus());
        verify(finalizationService).finish(drawGame, GameResult.DRAW, GameEndReason.DRAW_BY_RULE);
    }

    @Test
    void handlesResignationAndTimeoutDetection() {
        Game resignGame = inProgressGame(30L, new Board().getFen(), 0, 600);
        when(gameRepository.findById(30L)).thenReturn(Optional.of(resignGame));

        GameEventDTO resignEvent = gameService.resign(30L, 1L);
        assertEquals("RESIGNED", resignEvent.type());
        verify(finalizationService).finish(resignGame, GameResult.BLACK_WINS, GameEndReason.RESIGNATION);

        // claimTimeout falha enquanto ainda houver tempo
        Game runningGame = inProgressGame(31L, new Board().getFen(), 0, 600);
        when(gameRepository.findById(31L)).thenReturn(Optional.of(runningGame));
        BusinessRuleViolationException notExpired = assertThrows(BusinessRuleViolationException.class,
                () -> gameService.claimTimeout(31L, 2L));
        assertEquals("TIME_NOT_EXPIRED", notExpired.getErrorCode());

        // claimTimeout finaliza quando o relógio do jogador da vez zera
        runningGame.setLastMoveAt(LocalDateTime.now().minusSeconds(650));
        GameEventDTO timeoutEvent = gameService.claimTimeout(31L, 2L);
        assertEquals("TIMEOUT", timeoutEvent.type());
        verify(finalizationService).finish(runningGame, GameResult.BLACK_WINS, GameEndReason.TIMEOUT);
    }

    @Test
    void returnsPlayerAndOpponentTitlesInGameState() {
        Game game = inProgressGame(40L, new Board().getFen(), 0, 600);
        User white = new User();
        white.setId(1L);
        white.setNickname("Brancas");
        white.setActiveTitle("Estrategista");
        User black = new User();
        black.setId(2L);
        black.setNickname("Pretas");
        black.setActiveTitle("Teórico");

        when(gameRepository.findById(40L)).thenReturn(Optional.of(game));
        when(userRepository.findById(1L)).thenReturn(Optional.of(white));
        when(userRepository.findById(2L)).thenReturn(Optional.of(black));

        GameStateDTO state = gameService.getState(40L, 1L);

        assertEquals("Estrategista", state.myTitle());
        assertEquals("Pretas", state.opponentNickname());
        assertEquals("Teórico", state.opponentTitle());
        assertEquals(List.of("e3", "e4"), state.legalMoves().get("e2"));
    }

    @Test
    void detectsCaptureAndEnPassantAndComputesNextLegalMoves() {
        Game normalCaptureGame = inProgressGame(
                41L,
                "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2",
                2,
                600
        );
        when(gameRepository.findById(41L)).thenReturn(Optional.of(normalCaptureGame));
        when(gameMoveRepository.save(any(GameMove.class))).thenAnswer(inv -> inv.getArgument(0));

        GameEventDTO captureEvent = gameService.makeMove(41L, 1L, new GameMoveResquestDTO("e4", "d5", null));
        assertTrue(captureEvent.capture());
        assertFalse(captureEvent.legalMoves().isEmpty());

        Game enPassantGame = inProgressGame(
                42L,
                "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3",
                4,
                600
        );
        when(gameRepository.findById(42L)).thenReturn(Optional.of(enPassantGame));

        GameEventDTO enPassantEvent = gameService.makeMove(42L, 1L, new GameMoveResquestDTO("e5", "f6", null));
        assertTrue(enPassantEvent.capture());
    }
}
