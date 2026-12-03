package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.model.game.Game;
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
class GamePresenceServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private GameFinalizationService finalizationService;

    @Mock
    private GameEventPublisher publisher;

    private GamePresenceService presenceService;

    @BeforeEach
    void setUp() {
        presenceService = new GamePresenceService(gameRepository, finalizationService, publisher);
    }

    private Game inProgressGame(Long id, Long whiteId, Long blackId) {
        Game game = new Game();
        game.setId(id);
        game.setWhitePlayerId(whiteId);
        game.setBlackPlayerId(blackId);
        game.setCurrentFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
        game.setMoveNumber(0);
        game.setStatus(GameStatus.IN_PROGRESS);
        game.applyTimeControl(TimeControlDTO.DEFAULT);
        return game;
    }

    @Test
    void tracksMultipleSessionsAndOnlyMarksDisconnectedWhenLastSessionDrops() {
        Game game = inProgressGame(10L, 1L, 2L);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        presenceService.registerSession(10L, 1L, "sess-1", "sub-1");
        presenceService.registerSession(10L, 1L, "sess-2", "sub-2");
        assertTrue(presenceService.isPlayerConnected(10L, 1L));
        verify(publisher, never()).publish(any(), any());

        // queda da primeira aba mantém o jogador conectado
        presenceService.unregisterSession("sess-1");
        assertTrue(presenceService.isPlayerConnected(10L, 1L));
        assertNull(game.getWhiteDisconnectedAt());
        verify(publisher, never()).publish(any(), any());

        // queda da última aba marca desconexão e notifica o canal da partida
        presenceService.unregisterSession("sess-2");
        assertFalse(presenceService.isPlayerConnected(10L, 1L));
        assertNotNull(game.getWhiteDisconnectedAt());

        ArgumentCaptor<GameEventDTO> captor = ArgumentCaptor.forClass(GameEventDTO.class);
        verify(publisher).publish(eq(10L), captor.capture());
        assertEquals("PLAYER_DISCONNECTED", captor.getValue().type());
        assertEquals("WHITE", captor.getValue().affectedSide());
        assertEquals(GamePresenceService.DISCONNECT_GRACE_SECONDS, captor.getValue().reconnectGraceSeconds());
    }

    @Test
    void reconnectWithinGraceClearsTimestampAndPublishesReconnectedEvent() {
        Game game = inProgressGame(10L, 1L, 2L);
        game.setBlackDisconnectedAt(LocalDateTime.now().minusSeconds(15));
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        presenceService.registerSession(10L, 2L, "sess-black", "sub-1");

        assertNull(game.getBlackDisconnectedAt());
        ArgumentCaptor<GameEventDTO> captor = ArgumentCaptor.forClass(GameEventDTO.class);
        verify(publisher).publish(eq(10L), captor.capture());
        assertEquals("PLAYER_RECONNECTED", captor.getValue().type());
        assertEquals("BLACK", captor.getValue().affectedSide());
    }

    @Test
    void unregisterSubscriptionMarksDisconnectedWhenUniqueSubscriptionLeaves() {
        Game game = inProgressGame(15L, 1L, 2L);
        when(gameRepository.findById(15L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        presenceService.registerSession(15L, 2L, "sess-1", "sub-abc");
        presenceService.unregisterSubscription("sess-1", "sub-abc");

        assertFalse(presenceService.isPlayerConnected(15L, 2L));
        assertNotNull(game.getBlackDisconnectedAt());
        verify(publisher).publish(eq(15L), any(GameEventDTO.class));
    }

    @Test
    void checkAbandonedGamesFinishesGamesPastGracePeriodAndIgnoresRecentDisconnects() {
        LocalDateTime now = LocalDateTime.now();
        Game stillInGrace = inProgressGame(1L, 10L, 20L);
        stillInGrace.setWhiteDisconnectedAt(now.minusSeconds(30));

        Game whiteAbandoned = inProgressGame(2L, 10L, 20L);
        whiteAbandoned.setWhiteDisconnectedAt(now.minusSeconds(75));

        Game bothDisconnectedSameTime = inProgressGame(3L, 10L, 20L);
        LocalDateTime sameMoment = now.minusSeconds(90);
        bothDisconnectedSameTime.setWhiteDisconnectedAt(sameMoment);
        bothDisconnectedSameTime.setBlackDisconnectedAt(sameMoment);

        when(gameRepository.findByStatus(GameStatus.IN_PROGRESS))
                .thenReturn(List.of(stillInGrace, whiteAbandoned, bothDisconnectedSameTime));

        int finalized = presenceService.checkAbandonedGames();

        assertEquals(2, finalized);
        verify(finalizationService, never()).finish(eq(stillInGrace), any(), any());
        verify(finalizationService).finish(whiteAbandoned, GameResult.BLACK_WINS, GameEndReason.ABANDONMENT);
        verify(finalizationService).finish(bothDisconnectedSameTime, GameResult.DRAW, GameEndReason.ABANDONMENT);

        ArgumentCaptor<GameEventDTO> events = ArgumentCaptor.forClass(GameEventDTO.class);
        verify(publisher).publish(eq(2L), events.capture());
        assertEquals("ABANDONED", events.getValue().type());
        assertEquals("WHITE", events.getValue().affectedSide());
    }
}
