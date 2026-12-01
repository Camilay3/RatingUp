package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.GameHistoryItemDTO;
import com.quadcore.Ratingup.dto.game.LeaderboardEntryDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.*;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.PlayerRating;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.GameRepository;
import com.quadcore.Ratingup.repository.PlayerRatingRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameHistoryServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private PlayerRatingRepository playerRatingRepository;

    @Mock
    private UserRepository userRepository;

    private GameHistoryService historyService;

    @BeforeEach
    void setUp() {
        historyService = new GameHistoryService(gameRepository, playerRatingRepository, userRepository);
    }

    @Test
    void evaluatesMaterialScoreFromFen() {
        GameHistoryService.MaterialScore start = historyService.evaluateMaterialScore(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
        assertEquals(39, start.whitePoints());
        assertEquals(39, start.blackPoints());
        assertEquals(0, start.balance());

        GameHistoryService.MaterialScore queenUp = historyService.evaluateMaterialScore("4k3/8/8/8/8/8/4Q3/4K3 w - - 0 1");
        assertEquals(9, queenUp.whitePoints());
        assertEquals(0, queenUp.blackPoints());
        assertEquals(9, queenUp.balance());

        GameHistoryService.MaterialScore empty = historyService.evaluateMaterialScore(null);
        assertEquals(new GameHistoryService.MaterialScore(0, 0, 0), empty);
    }

    @Test
    void returnsPaginatedGameHistoryWithOpponentDetailsAndFilteredByCategory() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 16, 0);
        Game gameAsBlack = new Game();
        gameAsBlack.setId(100L);
        gameAsBlack.setWhitePlayerId(2L);
        gameAsBlack.setBlackPlayerId(1L);
        gameAsBlack.setStatus(GameStatus.FINISHED);
        gameAsBlack.setResult(GameResult.BLACK_WINS);
        gameAsBlack.setEndReason(GameEndReason.CHECKMATE);
        gameAsBlack.applyTimeControl(new TimeControlDTO(300, 0));
        gameAsBlack.setWhiteRatingBefore(420);
        gameAsBlack.setBlackRatingBefore(400);
        gameAsBlack.setWhiteRatingChange(-21);
        gameAsBlack.setBlackRatingChange(21);
        gameAsBlack.setMoveNumber(28);
        gameAsBlack.setStartedAt(now.minusMinutes(5));
        gameAsBlack.setFinishedAt(now);

        User opponent = new User();
        opponent.setId(2L);
        opponent.setNickname("Tal");

        PageRequest pageable = PageRequest.of(0, 10);
        when(gameRepository.findFinishedByPlayerAndCategory(1L, TimeControlCategory.BLITZ, GameStatus.FINISHED, pageable))
                .thenReturn(new PageImpl<>(List.of(gameAsBlack), pageable, 1));
        when(userRepository.findAllById(Set.of(2L))).thenReturn(List.of(opponent));

        Page<GameHistoryItemDTO> page = historyService.getMyHistory(1L, TimeControlCategory.BLITZ, 0, 10);

        assertEquals(1, page.getTotalElements());
        GameHistoryItemDTO item = page.getContent().get(0);
        assertEquals("BLACK", item.myColor());
        assertEquals("Tal", item.opponentNickname());
        assertEquals(400, item.myRatingBefore());
        assertEquals(21, item.myRatingChange());
        assertEquals(28, item.moveNumber());
    }

    @Test
    void buildsLeaderboardWithCorrectPageRankOffsets() {
        PlayerRating top = new PlayerRating();
        top.setUserId(5L);
        top.setCategory(TimeControlCategory.RAPID);
        top.setRating(1450);
        top.setGamesPlayed(12);
        top.setWins(10);
        top.setLosses(1);
        top.setDraws(1);
        top.setSkillLevel(SkillLevel.INTERMEDIATE);

        User player = new User();
        player.setId(5L);
        player.setNickname("Morphy");
        player.setAvatarurl("/avatars/morphy.png");

        PageRequest pageable = PageRequest.of(1, 5);
        when(playerRatingRepository.findByCategoryAndGamesPlayedGreaterThanEqualOrderByRatingDesc(
                TimeControlCategory.RAPID, 1, pageable))
                .thenReturn(new PageImpl<>(List.of(top), pageable, 6));
        when(userRepository.findAllById(Set.of(5L))).thenReturn(List.of(player));

        Page<LeaderboardEntryDTO> leaderboard = historyService.getLeaderboard(null, 1, 5);

        assertEquals(1, leaderboard.getContent().size());
        LeaderboardEntryDTO entry = leaderboard.getContent().get(0);
        assertEquals(6, entry.rank()); // página 1, tamanho 5 -> primeiro item é #6
        assertEquals("Morphy", entry.nickname());
        assertEquals(1450, entry.rating());
    }
}
