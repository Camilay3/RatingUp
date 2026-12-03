package com.quadcore.Ratingup.dto.game;

import com.quadcore.Ratingup.enums.*;

import java.util.List;
import java.util.Map;

public record GameStateDTO(
        Long gameId,
        String fen,
        int moveNumber,
        String turn,
        String myColor,
        GameStatus gameStatus,
        BoardStatus boardStatus,
        String opponentNickname,
        int initialTimeSeconds,
        int incrementSeconds,
        TimeControlCategory timeControlCategory,
        GameResult result,
        GameEndReason endReason,
        Integer myRatingChange,
        Integer myRating,
        Integer opponentRating,
        long whiteTimeMs,
        long blackTimeMs,
        boolean opponentDisconnected,
        Long opponentReconnectRemainingSeconds,
        List<String> movesPlayed,
        String myTitle,
        String opponentTitle,
        Map<String, List<String>> legalMoves
) {}