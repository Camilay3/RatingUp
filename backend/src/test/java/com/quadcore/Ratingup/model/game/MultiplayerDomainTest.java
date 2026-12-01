package com.quadcore.Ratingup.model.game;

import com.github.bhlangonijr.chesslib.Side;
import com.quadcore.Ratingup.dto.game.GameHistoryItemDTO;
import com.quadcore.Ratingup.dto.game.GameMoveResponseDTO;
import com.quadcore.Ratingup.dto.game.LeaderboardEntryDTO;
import com.quadcore.Ratingup.dto.game.MatchmakingJoinRequestDTO;
import com.quadcore.Ratingup.dto.game.MatchmakingQueueResponseDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.SkillLevel;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class MultiplayerDomainTest {

    @Test
    void matchmakingJoinRequestResolvesDefaultAndCustomTimeControls() {
        MatchmakingJoinRequestDTO empty = new MatchmakingJoinRequestDTO(null, null);
        assertEquals(TimeControlDTO.DEFAULT, empty.toTimeControl());

        MatchmakingJoinRequestDTO blitz = new MatchmakingJoinRequestDTO(180, 2);
        TimeControlDTO resolved = blitz.toTimeControl();
        assertEquals(180, resolved.initialSeconds());
        assertEquals(2, resolved.incrementSeconds());
        assertEquals(TimeControlCategory.BLITZ, resolved.category());
    }

    @Test
    void matchmakingQueueEntryAppliesTimeControlAndChecksEquality() {
        MatchmakingQueueEntry entry = new MatchmakingQueueEntry();
        assertEquals(MatchmakingStatus.WAITING, entry.getStatus());

        entry.applyTimeControl(new TimeControlDTO(600, 5));
        assertEquals(600, entry.getInitialTimeSeconds());
        assertEquals(5, entry.getIncrementSeconds());
        assertEquals(TimeControlCategory.RAPID, entry.getTimeControlCategory());
        assertEquals(new TimeControlDTO(600, 5), entry.timeControl());

        MatchmakingQueueEntry same = new MatchmakingQueueEntry();
        MatchmakingQueueEntry different = new MatchmakingQueueEntry();
        assertNotEquals(entry, same); // id ainda nulo

        entry.setId(10L);
        same.setId(10L);
        different.setId(11L);
        assertEquals(entry, same);
        assertEquals(entry.hashCode(), same.hashCode());
        assertNotEquals(entry, different);
    }

    @Test
    void gameMoveStoresTurnDataAndChecksEquality() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 16, 0);
        GameMove move = new GameMove();
        move.setGameId(7L);
        move.setPlayerId(2L);
        move.setMoveNumber(1);
        move.setSide(Side.WHITE);
        move.setFromSquare("e2");
        move.setToSquare("e4");
        move.setUci("e2e4");
        move.setFenAfter("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1");
        move.setTimeSpentMs(1200L);
        move.setRemainingTimeMs(598800L);
        move.setCreatedAt(now);

        assertEquals(7L, move.getGameId());
        assertEquals(Side.WHITE, move.getSide());
        assertEquals("e2e4", move.getUci());
        assertEquals(1200L, move.getTimeSpentMs());

        GameMove copy = new GameMove();
        assertNotEquals(move, copy);
        move.setId(1L);
        copy.setId(1L);
        assertEquals(move, copy);
    }

    @Test
    void gameStoresSessionAndDisconnectionTimestampsAndEnumsExposeNewValues() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 16, 10);
        Game game = new Game();
        game.setStartedAt(now);
        game.setWhiteDisconnectedAt(now.plusSeconds(10));
        game.setBlackDisconnectedAt(now.plusSeconds(20));

        assertEquals(now, game.getStartedAt());
        assertEquals(now.plusSeconds(10), game.getWhiteDisconnectedAt());
        assertEquals(now.plusSeconds(20), game.getBlackDisconnectedAt());
        assertNotNull(GameEndReason.valueOf("ABANDONMENT"));
        assertNotNull(GameEndReason.valueOf("DRAW_AGREEMENT"));
        assertEquals(4, MatchmakingStatus.values().length);
    }

    @Test
    void multiplayerDtosPreserveFields() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 16, 15);

        MatchmakingQueueResponseDTO queueDto = new MatchmakingQueueResponseDTO(
                1L, MatchmakingStatus.MATCHED, 300, 0, TimeControlCategory.BLITZ, 420, 99L, now);
        GameMoveResponseDTO moveDto = new GameMoveResponseDTO(
                4, 5L, "BLACK", "e7", "e5", null, "e7e5", "fen", 850L, 299150L, now);
        GameHistoryItemDTO historyDto = new GameHistoryItemDTO(
                99L, 8L, "Oponente", "WHITE", GameResult.WHITE_WINS, GameEndReason.CHECKMATE,
                TimeControlCategory.BLITZ, 300, 0, 420, 16, 34, now.minusMinutes(10), now);
        LeaderboardEntryDTO leaderboardDto = new LeaderboardEntryDTO(
                1, 5L, "Mestre", "/avatars/1.png", 1450, 20, 15, 3, 2, SkillLevel.INTERMEDIATE);

        assertEquals(99L, queueDto.matchedGameId());
        assertEquals("e7e5", moveDto.uci());
        assertEquals(GameEndReason.CHECKMATE, historyDto.endReason());
        assertEquals(1, leaderboardDto.rank());
    }
}
