package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.enums.GameStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.repository.GameRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameFinalizationServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private EloRatingService eloRatingService;

    @Mock
    private SkillLevelService skillLevelService;

    @Mock
    private AntiCheatService antiCheatService;

    @InjectMocks
    private GameFinalizationService finalizationService;

    @Test
    void finishesGameAppliesEloRefreshesSkillLevelsAndRunsAntiCheat() {
        Game game = new Game();
        game.setId(50L);
        game.setWhitePlayerId(1L);
        game.setBlackPlayerId(2L);
        game.setStatus(GameStatus.IN_PROGRESS);
        game.applyTimeControl(TimeControlDTO.DEFAULT);

        finalizationService.finish(game, GameResult.WHITE_WINS, GameEndReason.CHECKMATE);

        assertEquals(GameStatus.FINISHED, game.getStatus());
        assertEquals(GameResult.WHITE_WINS, game.getResult());
        assertEquals(GameEndReason.CHECKMATE, game.getEndReason());
        assertNotNull(game.getFinishedAt());

        verify(gameRepository, times(2)).saveAndFlush(game);
        verify(eloRatingService).applyResult(game);
        verify(skillLevelService).refresh(1L, TimeControlCategory.RAPID);
        verify(skillLevelService).refresh(2L, TimeControlCategory.RAPID);
        verify(antiCheatService).analyze(game);
        verify(gameRepository).save(game);
    }

    @Test
    void rejectsDoubleFinalization() {
        Game finished = new Game();
        finished.setStatus(GameStatus.FINISHED);

        BusinessRuleViolationException ex = assertThrows(BusinessRuleViolationException.class,
                () -> finalizationService.finish(finished, GameResult.DRAW, GameEndReason.DRAW_BY_RULE));
        assertEquals("GAME_ALREADY_FINISHED", ex.getErrorCode());
        verifyNoInteractions(eloRatingService, skillLevelService, antiCheatService);
    }
}
