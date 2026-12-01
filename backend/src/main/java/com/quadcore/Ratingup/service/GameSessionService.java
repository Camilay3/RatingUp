package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.dto.game.GameMoveResponseDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.mapper.GameMapper;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.GameMove;
import com.quadcore.Ratingup.repository.GameMoveRepository;
import com.quadcore.Ratingup.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class GameSessionService {

    private final GameRepository gameRepository;
    private final GameMoveRepository gameMoveRepository;
    private final GameFinalizationService finalizationService;
    private final GameEventPublisher publisher;

    public void assertTransition(GameStatus current, GameStatus target) {
        boolean valid = (current == GameStatus.WAITING && target == GameStatus.IN_PROGRESS)
                || (current == GameStatus.IN_PROGRESS && target == GameStatus.FINISHED);
        if (!valid) {
            throw new BusinessRuleViolationException(
                    "Transição de estado inválida: " + current + " -> " + target,
                    "INVALID_GAME_STATE_TRANSITION"
            );
        }
    }

    @Transactional
    public Game createMatchedSession(Long firstPlayerId, Long secondPlayerId, TimeControlDTO timeControl) {
        if (firstPlayerId == null || secondPlayerId == null || firstPlayerId.equals(secondPlayerId)) {
            throw new BusinessRuleViolationException("Jogadores inválidos para partida", "INVALID_MATCH_PLAYERS");
        }

        TimeControlDTO effectiveControl = timeControl == null ? TimeControlDTO.DEFAULT : timeControl;
        boolean firstIsWhite = ThreadLocalRandom.current().nextBoolean();
        LocalDateTime now = LocalDateTime.now();

        Game game = new Game();
        game.setWhitePlayerId(firstIsWhite ? firstPlayerId : secondPlayerId);
        game.setBlackPlayerId(firstIsWhite ? secondPlayerId : firstPlayerId);
        game.setCurrentFen(new Board().getFen());
        game.setMoveNumber(0);
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setStartedAt(now);
        game.setLastMoveAt(now);
        game.applyTimeControl(effectiveControl);
        return gameRepository.save(game);
    }

    @Transactional
    public Game activateSession(Game game, Long joiningUserId) {
        assertTransition(game.getStatus(), GameStatus.IN_PROGRESS);

        if (joiningUserId.equals(game.getWhitePlayerId())) {
            throw new BusinessRuleViolationException(
                    "Você não pode entrar na sua própria partida", "CANNOT_JOIN_OWN_GAME");
        }

        if (ThreadLocalRandom.current().nextBoolean()) {
            game.setBlackPlayerId(game.getWhitePlayerId());
            game.setWhitePlayerId(joiningUserId);
        } else {
            game.setBlackPlayerId(joiningUserId);
        }

        LocalDateTime now = LocalDateTime.now();
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setStartedAt(now);
        game.setLastMoveAt(now);
        return gameRepository.save(game);
    }

    public GameMove recordTurn(
            Game game,
            Long playerId,
            Side side,
            Move move,
            String uci,
            String fenAfter,
            long spentMs,
            long remainingMs) {
        GameMove entity = new GameMove();
        entity.setGameId(game.getId());
        entity.setPlayerId(playerId);
        entity.setMoveNumber(game.getMoveNumber());
        entity.setSide(side);
        entity.setFromSquare(move.getFrom().toString().toLowerCase());
        entity.setToSquare(move.getTo().toString().toLowerCase());
        entity.setPromotion(uci != null && uci.length() == 5 ? uci.substring(4) : null);
        entity.setUci(uci);
        entity.setFenAfter(fenAfter);
        entity.setTimeSpentMs(spentMs);
        entity.setRemainingTimeMs(remainingMs);
        return gameMoveRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<GameMoveResponseDTO> listMoves(Long gameId, Long requesterId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Partida não encontrada"));

        if (!requesterId.equals(game.getWhitePlayerId()) && !requesterId.equals(game.getBlackPlayerId())) {
            throw new UnauthorizedOperationException("Você não participa desta partida");
        }

        return gameMoveRepository.findByGameIdOrderByMoveNumberAsc(gameId).stream()
                .map(GameMapper::toMoveDTO)
                .toList();
    }

    @Scheduled(fixedDelayString = "${app.game.timeout-check-ms:5000}")
    @Transactional
    public int checkExpiredClocks() {
        List<Game> inProgressGames = gameRepository.findByStatus(GameStatus.IN_PROGRESS);
        if (inProgressGames.isEmpty()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        int expiredCount = 0;

        for (Game game : inProgressGames) {
            Board board = new Board();
            if (game.getCurrentFen() != null && !game.getCurrentFen().isBlank()) {
                board.loadFromFen(game.getCurrentFen());
            }
            Side turn = board.getSideToMove();
            if (game.remainingMs(turn, now) > 0) {
                continue;
            }

            try {
                assertTransition(game.getStatus(), GameStatus.FINISHED);
                GameResult result = turn == Side.WHITE ? GameResult.BLACK_WINS : GameResult.WHITE_WINS;
                finalizationService.finish(game, result, GameEndReason.TIMEOUT);
            } catch (BusinessRuleViolationException ignored) {
                continue;
            }

            publishAfterCommit(game.getId(), GameMapper.toTimeoutEvent(game, turn, statusOf(board)));
            expiredCount++;
        }

        return expiredCount;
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
