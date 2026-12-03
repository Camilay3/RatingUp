package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.PlayerRating;
import com.quadcore.Ratingup.repository.PlayerRatingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EloRatingServiceTest {

    @Mock
    private PlayerRatingRepository ratingRepository;

    private EloRatingService eloRatingService;

    @BeforeEach
    void setUp() {
        eloRatingService = new EloRatingService(ratingRepository, new EloCalculator());
    }

    private PlayerRating ratingFor(Long userId, int rating, int gamesPlayed) {
        PlayerRating pr = new PlayerRating();
        pr.setUserId(userId);
        pr.setCategory(TimeControlCategory.RAPID);
        pr.setRating(rating);
        pr.setGamesPlayed(gamesPlayed);
        return pr;
    }

    @Test
    void locksRatingsInAscendingUserIdOrderAndAppliesDeltas() {
        Game game = new Game();
        game.setId(1L);
        game.setWhitePlayerId(20L);
        game.setBlackPlayerId(5L);
        game.applyTimeControl(TimeControlDTO.DEFAULT);
        game.setResult(GameResult.WHITE_WINS);

        PlayerRating whiteRating = ratingFor(20L, 400, 0);
        PlayerRating blackRating = ratingFor(5L, 400, 0);

        when(ratingRepository.findForUpdate(5L, TimeControlCategory.RAPID)).thenReturn(Optional.of(blackRating));
        when(ratingRepository.findForUpdate(20L, TimeControlCategory.RAPID)).thenReturn(Optional.of(whiteRating));

        eloRatingService.applyResult(game);

        InOrder lockOrder = inOrder(ratingRepository);
        lockOrder.verify(ratingRepository).insertIfAbsent(5L, "RAPID", PlayerRating.DEFAULT_RATING);
        lockOrder.verify(ratingRepository).findForUpdate(5L, TimeControlCategory.RAPID);
        lockOrder.verify(ratingRepository).insertIfAbsent(20L, "RAPID", PlayerRating.DEFAULT_RATING);
        lockOrder.verify(ratingRepository).findForUpdate(20L, TimeControlCategory.RAPID);

        assertEquals(400, game.getWhiteRatingBefore());
        assertEquals(400, game.getBlackRatingBefore());
        assertEquals(20, game.getWhiteRatingChange());
        assertEquals(-20, game.getBlackRatingChange());
        assertEquals(420, whiteRating.getRating());
        assertEquals(380, blackRating.getRating());
        assertEquals(1, whiteRating.getWins());
        assertEquals(1, blackRating.getLosses());
        assertEquals(1, whiteRating.getGamesPlayed());
    }

    @Test
    void clampsRatingAtMinimumFloorOnLoss() {
        Game game = new Game();
        game.setId(2L);
        game.setWhitePlayerId(1L);
        game.setBlackPlayerId(2L);
        game.applyTimeControl(TimeControlDTO.DEFAULT);
        game.setResult(GameResult.BLACK_WINS);

        PlayerRating whiteRating = ratingFor(1L, PlayerRating.MIN_RATING, 50);
        PlayerRating blackRating = ratingFor(2L, 800, 50);

        when(ratingRepository.findForUpdate(1L, TimeControlCategory.RAPID)).thenReturn(Optional.of(whiteRating));
        when(ratingRepository.findForUpdate(2L, TimeControlCategory.RAPID)).thenReturn(Optional.of(blackRating));

        eloRatingService.applyResult(game);

        assertEquals(PlayerRating.MIN_RATING, whiteRating.getRating());
        assertEquals(0, game.getWhiteRatingChange());
    }
}
