package com.quadcore.Ratingup.mapper;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.quadcore.Ratingup.dto.game.*;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.GameMove;
import com.quadcore.Ratingup.model.game.PlayerRating;
import com.quadcore.Ratingup.enums.SkillLevel;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class GameMapper {

    public static final long DEFAULT_RECONNECT_GRACE_SECONDS = 60L;

    public static GameEventDTO toEvent(Game game, Move move, Side turn, BoardStatus boardStatus,
                                     boolean capture, Map<String, List<String>> legalMoves) {
        return build("MOVE", game,
                move.getFrom().toString().toLowerCase(),
                move.getTo().toString().toLowerCase(),
                turn, boardStatus, null, null, capture, legalMoves);
    }

    public static GameEventDTO toStartedEvent(Game game) {
        return build("STARTED", game, null, null, Side.WHITE, BoardStatus.NORMAL, null, null, false, Map.of());
    }

    public static GameEventDTO toResignedEvent(Game game, Side turn, BoardStatus boardStatus) {
        return build("RESIGNED", game, null, null, turn, boardStatus, null, null, false, Map.of());
    }

    public static GameEventDTO toTimeoutEvent(Game game, Side turn, BoardStatus boardStatus) {
        return build("TIMEOUT", game, null, null, turn, boardStatus, null, null, false, Map.of());
    }

    public static GameEventDTO toPlayerDisconnectedEvent(Game game, Side disconnectedSide, Side turn,
                                                           BoardStatus boardStatus, long graceSeconds) {
        return build("PLAYER_DISCONNECTED", game, null, null, turn, boardStatus,
                disconnectedSide.name(), graceSeconds, false, Map.of());
    }

    public static GameEventDTO toPlayerReconnectedEvent(Game game, Side reconnectedSide, Side turn,
                                                          BoardStatus boardStatus) {
        return build("PLAYER_RECONNECTED", game, null, null, turn, boardStatus,
                reconnectedSide.name(), null, false, Map.of());
    }

    public static GameEventDTO toAbandonedEvent(Game game, Side abandonedSide, Side turn,
                                                BoardStatus boardStatus) {
        return build("ABANDONED", game, null, null, turn, boardStatus,
                abandonedSide == null ? null : abandonedSide.name(), null, false, Map.of());
    }

    private static GameEventDTO build(String type, Game game, String from, String to,
                                      Side turn, BoardStatus boardStatus,
                                      String affectedSide, Long reconnectGraceSeconds,
                                      boolean capture, Map<String, List<String>> legalMoves) {
        LocalDateTime now = LocalDateTime.now();
        return new GameEventDTO(
                type,
                game.getId(),
                game.getMoveNumber(),
                from,
                to,
                game.getCurrentFen(),
                turn.name(),
                boardStatus,
                game.getStatus(),
                game.getResult(),
                game.getEndReason(),
                game.getWhiteRatingChange(),
                game.getBlackRatingChange(),
                game.remainingMs(Side.WHITE, now),
                game.remainingMs(Side.BLACK, now),
                affectedSide,
                reconnectGraceSeconds,
                capture,
                legalMoves == null ? Map.of() : legalMoves);
    }

    public static GameStateDTO toState(Game game, Side turn, Side myColor,
                                       BoardStatus boardStatus, String opponentNickname,
                                       Integer myRating, Integer opponentRating,
                                       String myTitle, String opponentTitle,
                                       Map<String, List<String>> legalMoves) {
        Integer myChange = myColor == Side.WHITE ? game.getWhiteRatingChange() : game.getBlackRatingChange();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime opponentDisconnectedAt = myColor == Side.WHITE
                ? game.getBlackDisconnectedAt()
                : game.getWhiteDisconnectedAt();
        boolean opponentDisconnected = game.getStatus() == GameStatus.IN_PROGRESS && opponentDisconnectedAt != null;
        Long remainingGraceSeconds = null;
        if (opponentDisconnected) {
            long elapsed = Math.max(0, Duration.between(opponentDisconnectedAt, now).getSeconds());
            remainingGraceSeconds = Math.max(0L, DEFAULT_RECONNECT_GRACE_SECONDS - elapsed);
        }
        List<String> moves = game.getMovesPlayed() == null || game.getMovesPlayed().isBlank()
                ? List.of()
                : Arrays.stream(game.getMovesPlayed().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();
        return new GameStateDTO(
                game.getId(), game.getCurrentFen(), game.getMoveNumber(), turn.name(), myColor.name(),
                game.getStatus(), boardStatus, opponentNickname,
                game.getInitialTimeSeconds(), game.getIncrementSeconds(), game.getTimeControlCategory(),
                game.getResult(), game.getEndReason(), myChange,
                myRating, opponentRating,
                game.remainingMs(Side.WHITE, now), game.remainingMs(Side.BLACK, now),
                opponentDisconnected, remainingGraceSeconds, moves, myTitle, opponentTitle,
                legalMoves == null ? Map.of() : legalMoves);
    }

    public static GameMoveResponseDTO toMoveDTO(GameMove move) {
        return new GameMoveResponseDTO(
                move.getMoveNumber(),
                move.getPlayerId(),
                move.getSide().name(),
                move.getFromSquare(),
                move.getToSquare(),
                move.getPromotion(),
                move.getUci(),
                move.getFenAfter(),
                move.getTimeSpentMs(),
                move.getRemainingTimeMs(),
                move.getCreatedAt()
        );
    }

    public static GameSummaryDTO toSummary(Game game, Side myColor, String opponentNickname) {
        return new GameSummaryDTO(
                game.getId(),
                game.getStatus(),
                myColor == null ? null : myColor.name(),
                opponentNickname,
                game.getInitialTimeSeconds(),
                game.getIncrementSeconds(),
                game.getTimeControlCategory());
    }

    public static PlayerRatingDTO toRatingDTO(PlayerRating p) {
        return new PlayerRatingDTO(p.getCategory(), p.getRating(), p.getGamesPlayed(),
                p.getWins(), p.getLosses(), p.getDraws(), p.getPerformanceRating(), p.getSkillLevel());
    }

    /** Categoria que o jogador nunca jogou: rating inicial, sem partidas e sem classificação. */
    public static PlayerRatingDTO toDefaultRatingDTO(TimeControlCategory category) {
        return new PlayerRatingDTO(category, PlayerRating.DEFAULT_RATING, 0, 0, 0, 0, null, SkillLevel.UNRATED);
    }
}