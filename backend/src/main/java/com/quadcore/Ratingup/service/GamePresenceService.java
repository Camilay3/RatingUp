package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.mapper.GameMapper;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class GamePresenceService {

    public static final long DISCONNECT_GRACE_SECONDS = GameMapper.DEFAULT_RECONNECT_GRACE_SECONDS;

    private record SubscriptionKey(String sessionId, String subscriptionId) {}
    private record ParticipantKey(Long gameId, Long userId) {}

    private final GameRepository gameRepository;
    private final GameFinalizationService finalizationService;
    private final GameEventPublisher publisher;

    private final Object presenceLock = new Object();
    private final ConcurrentHashMap<SubscriptionKey, ParticipantKey> subscriptions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ParticipantKey, Set<SubscriptionKey>> activeConnections = new ConcurrentHashMap<>();

    @Transactional
    public void registerSession(Long gameId, Long userId, String sessionId, String subscriptionId) {
        if (gameId == null || userId == null || sessionId == null) {
            return;
        }

        SubscriptionKey subKey = new SubscriptionKey(sessionId, subscriptionId == null ? "" : subscriptionId);
        ParticipantKey participant = new ParticipantKey(gameId, userId);

        synchronized (presenceLock) {
            subscriptions.put(subKey, participant);
            activeConnections.computeIfAbsent(participant, k -> ConcurrentHashMap.newKeySet()).add(subKey);
        }

        markReconnectedIfNeeded(gameId, userId);
    }

    @Transactional
    public void unregisterSubscription(String sessionId, String subscriptionId) {
        if (sessionId == null) {
            return;
        }

        SubscriptionKey subKey = new SubscriptionKey(sessionId, subscriptionId == null ? "" : subscriptionId);
        ParticipantKey disconnectedParticipant = null;

        synchronized (presenceLock) {
            ParticipantKey participant = subscriptions.remove(subKey);
            if (participant != null && removeConnection(participant, subKey)) {
                disconnectedParticipant = participant;
            }
        }

        if (disconnectedParticipant != null) {
            markDisconnectedIfInProgress(disconnectedParticipant.gameId(), disconnectedParticipant.userId());
        }
    }

    @Transactional
    public void unregisterSession(String sessionId) {
        if (sessionId == null) {
            return;
        }

        List<ParticipantKey> disconnectedParticipants = new ArrayList<>();
        synchronized (presenceLock) {
            Iterator<Map.Entry<SubscriptionKey, ParticipantKey>> it = subscriptions.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<SubscriptionKey, ParticipantKey> entry = it.next();
                if (sessionId.equals(entry.getKey().sessionId())) {
                    it.remove();
                    if (removeConnection(entry.getValue(), entry.getKey())) {
                        disconnectedParticipants.add(entry.getValue());
                    }
                }
            }
        }

        for (ParticipantKey participant : disconnectedParticipants) {
            markDisconnectedIfInProgress(participant.gameId(), participant.userId());
        }
    }

    public boolean isPlayerConnected(Long gameId, Long userId) {
        Set<SubscriptionKey> connections = activeConnections.get(new ParticipantKey(gameId, userId));
        return connections != null && !connections.isEmpty();
    }

    @Scheduled(fixedDelayString = "${app.game.disconnect-check-ms:5000}")
    @Transactional
    public int checkAbandonedGames() {
        List<Game> inProgressGames = gameRepository.findByStatus(GameStatus.IN_PROGRESS);
        if (inProgressGames.isEmpty()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        int abandonedCount = 0;

        for (Game game : inProgressGames) {
            boolean whiteExpired = isGraceExpired(game.getWhiteDisconnectedAt(), now);
            boolean blackExpired = isGraceExpired(game.getBlackDisconnectedAt(), now);
            if (!whiteExpired && !blackExpired) {
                continue;
            }

            Side abandonedSide;
            GameResult result;
            if (whiteExpired && blackExpired) {
                if (game.getWhiteDisconnectedAt().isBefore(game.getBlackDisconnectedAt())) {
                    abandonedSide = Side.WHITE;
                    result = GameResult.BLACK_WINS;
                } else if (game.getBlackDisconnectedAt().isBefore(game.getWhiteDisconnectedAt())) {
                    abandonedSide = Side.BLACK;
                    result = GameResult.WHITE_WINS;
                } else {
                    abandonedSide = null;
                    result = GameResult.DRAW;
                }
            } else if (whiteExpired) {
                abandonedSide = Side.WHITE;
                result = GameResult.BLACK_WINS;
            } else {
                abandonedSide = Side.BLACK;
                result = GameResult.WHITE_WINS;
            }

            try {
                finalizationService.finish(game, result, GameEndReason.ABANDONMENT);
            } catch (BusinessRuleViolationException ignored) {
                continue;
            }

            Board board = loadBoard(game);
            publishAfterCommit(
                    game.getId(),
                    GameMapper.toAbandonedEvent(game, abandonedSide, board.getSideToMove(), statusOf(board))
            );
            abandonedCount++;
        }

        return abandonedCount;
    }

    private boolean removeConnection(ParticipantKey participant, SubscriptionKey subKey) {
        Set<SubscriptionKey> remaining = activeConnections.get(participant);
        if (remaining == null) {
            return false;
        }
        remaining.remove(subKey);
        if (remaining.isEmpty()) {
            activeConnections.remove(participant);
            return true;
        }
        return false;
    }

    private void markReconnectedIfNeeded(Long gameId, Long userId) {
        Game game = gameRepository.findById(gameId).orElse(null);
        if (game == null || game.getStatus() != GameStatus.IN_PROGRESS) {
            return;
        }

        Side side = sideOf(game, userId);
        if (side == null) {
            return;
        }

        boolean wasDisconnected = side == Side.WHITE
                ? game.getWhiteDisconnectedAt() != null
                : game.getBlackDisconnectedAt() != null;
        if (!wasDisconnected) {
            return;
        }

        if (side == Side.WHITE) {
            game.setWhiteDisconnectedAt(null);
        } else {
            game.setBlackDisconnectedAt(null);
        }
        gameRepository.save(game);

        Board board = loadBoard(game);
        publishAfterCommit(
                game.getId(),
                GameMapper.toPlayerReconnectedEvent(game, side, board.getSideToMove(), statusOf(board))
        );
    }

    private void markDisconnectedIfInProgress(Long gameId, Long userId) {
        Game game = gameRepository.findById(gameId).orElse(null);
        if (game == null || game.getStatus() != GameStatus.IN_PROGRESS) {
            return;
        }

        Side side = sideOf(game, userId);
        if (side == null) {
            return;
        }

        boolean alreadyMarked = side == Side.WHITE
                ? game.getWhiteDisconnectedAt() != null
                : game.getBlackDisconnectedAt() != null;
        if (alreadyMarked) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        if (side == Side.WHITE) {
            game.setWhiteDisconnectedAt(now);
        } else {
            game.setBlackDisconnectedAt(now);
        }
        gameRepository.save(game);

        Board board = loadBoard(game);
        publishAfterCommit(
                game.getId(),
                GameMapper.toPlayerDisconnectedEvent(
                        game, side, board.getSideToMove(), statusOf(board), DISCONNECT_GRACE_SECONDS)
        );
    }

    private boolean isGraceExpired(LocalDateTime disconnectedAt, LocalDateTime now) {
        return disconnectedAt != null
                && Duration.between(disconnectedAt, now).getSeconds() >= DISCONNECT_GRACE_SECONDS;
    }

    private Side sideOf(Game game, Long userId) {
        if (userId.equals(game.getWhitePlayerId())) return Side.WHITE;
        if (userId.equals(game.getBlackPlayerId())) return Side.BLACK;
        return null;
    }

    private Board loadBoard(Game game) {
        Board board = new Board();
        if (game.getCurrentFen() != null && !game.getCurrentFen().isBlank()) {
            board.loadFromFen(game.getCurrentFen());
        }
        return board;
    }

    private BoardStatus statusOf(Board board) {
        if (board.isMated()) return BoardStatus.CHECKMATE;
        if (board.isDraw()) return BoardStatus.DRAW;
        if (board.isKingAttacked()) return BoardStatus.CHECK;
        return BoardStatus.NORMAL;
    }

    private void publishAfterCommit(Long gameId, GameEventDTO event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publisher.publish(gameId, event);
                }
            });
        } else {
            publisher.publish(gameId, event);
        }
    }
}
