package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.GameHistoryItemDTO;
import com.quadcore.Ratingup.dto.game.LeaderboardEntryDTO;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.PlayerRating;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.GameRepository;
import com.quadcore.Ratingup.repository.PlayerRatingRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    public record MaterialScore(int whitePoints, int blackPoints, int balance) {}

    private final GameRepository gameRepository;
    private final PlayerRatingRepository playerRatingRepository;
    private final UserRepository userRepository;

    public MaterialScore evaluateMaterialScore(String fen) {
        if (fen == null || fen.isBlank()) {
            return new MaterialScore(0, 0, 0);
        }

        String boardPart = fen.split(" ")[0];
        int whitePoints = 0;
        int blackPoints = 0;

        for (int i = 0; i < boardPart.length(); i++) {
            char piece = boardPart.charAt(i);
            int value = pieceValue(Character.toLowerCase(piece));
            if (value == 0) continue;

            if (Character.isUpperCase(piece)) {
                whitePoints += value;
            } else {
                blackPoints += value;
            }
        }
        return new MaterialScore(whitePoints, blackPoints, whitePoints - blackPoints);
    }

    @Transactional(readOnly = true)
    public Page<GameHistoryItemDTO> getMyHistory(Long userId, TimeControlCategory category, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<Game> gamesPage = category == null
                ? gameRepository.findFinishedByPlayer(userId, GameStatus.FINISHED, pageable)
                : gameRepository.findFinishedByPlayerAndCategory(userId, category, GameStatus.FINISHED, pageable);

        Set<Long> opponentIds = gamesPage.getContent().stream()
                .map(g -> userId.equals(g.getWhitePlayerId()) ? g.getBlackPlayerId() : g.getWhitePlayerId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, User> usersById = opponentIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(opponentIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<GameHistoryItemDTO> items = gamesPage.getContent().stream()
                .map(g -> toHistoryItem(g, userId, usersById))
                .toList();

        return new PageImpl<>(items, gamesPage.getPageable(), gamesPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<LeaderboardEntryDTO> getLeaderboard(TimeControlCategory category, int page, int size) {
        TimeControlCategory effectiveCategory = category == null ? TimeControlCategory.RAPID : category;
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<PlayerRating> ratingsPage = playerRatingRepository
                .findByCategoryAndGamesPlayedGreaterThanEqualOrderByRatingDesc(effectiveCategory, 1, pageable);

        Set<Long> userIds = ratingsPage.getContent().stream()
                .map(PlayerRating::getUserId)
                .collect(Collectors.toSet());

        Map<Long, User> usersById = userIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(userIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<PlayerRating> rows = ratingsPage.getContent();
        List<LeaderboardEntryDTO> entries = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            PlayerRating row = rows.get(i);
            User user = usersById.get(row.getUserId());
            int rank = safePage * safeSize + i + 1;
            entries.add(new LeaderboardEntryDTO(
                    rank,
                    row.getUserId(),
                    user != null && user.getNickname() != null ? user.getNickname() : "Jogador",
                    user != null ? user.getAvatarUrl() : null,
                    row.getRating(),
                    row.getGamesPlayed(),
                    row.getWins(),
                    row.getLosses(),
                    row.getDraws(),
                    row.getSkillLevel()
            ));
        }

        return new PageImpl<>(entries, ratingsPage.getPageable(), ratingsPage.getTotalElements());
    }

    private GameHistoryItemDTO toHistoryItem(Game game, Long userId, Map<Long, User> usersById) {
        boolean isWhite = userId.equals(game.getWhitePlayerId());
        Long opponentId = isWhite ? game.getBlackPlayerId() : game.getWhitePlayerId();
        User opponent = opponentId == null ? null : usersById.get(opponentId);
        String opponentNickname = opponent != null && opponent.getNickname() != null
                ? opponent.getNickname()
                : "Jogador";

        return new GameHistoryItemDTO(
                game.getId(),
                opponentId,
                opponentNickname,
                isWhite ? "WHITE" : "BLACK",
                game.getResult(),
                game.getEndReason(),
                game.getTimeControlCategory(),
                game.getInitialTimeSeconds(),
                game.getIncrementSeconds(),
                isWhite ? game.getWhiteRatingBefore() : game.getBlackRatingBefore(),
                isWhite ? game.getWhiteRatingChange() : game.getBlackRatingChange(),
                game.getMoveNumber(),
                game.getStartedAt(),
                game.getFinishedAt()
        );
    }

    private int pieceValue(char lowerPiece) {
        return switch (lowerPiece) {
            case 'p' -> 1;
            case 'n', 'b' -> 3;
            case 'r' -> 5;
            case 'q' -> 9;
            default -> 0;
        };
    }
}
