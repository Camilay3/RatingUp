package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.enums.AchievementCodes;
import com.quadcore.Ratingup.enums.GameEndReason;
import com.quadcore.Ratingup.enums.GameResult;
import com.quadcore.Ratingup.event.BoardPracticeCompletedEvent;
import com.quadcore.Ratingup.event.GameFinishedEvent;
import com.quadcore.Ratingup.event.LessonCompletedEvent;
import com.quadcore.Ratingup.event.QuizAnsweredEvent;
import com.quadcore.Ratingup.event.TacticalMoveEvent;
import com.quadcore.Ratingup.event.UserLoggedInEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class AchievementEventListenerTest {

    @Mock
    private AchievementService achievementService;

    @InjectMocks
    private AchievementEventListener listener;

    @Test
    void onUserLoggedIn_EvaluatesFirstLogin() {
        listener.onUserLoggedIn(new UserLoggedInEvent(10L));
        verify(achievementService).evaluateIncremental(10L, AchievementCodes.FIRST_LOGIN, 1, "LOGIN");

        listener.onUserLoggedIn(new UserLoggedInEvent(null));
        verifyNoMoreInteractions(achievementService);
    }

    @Test
    void onLessonCompleted_EvaluatesLessonAndOptionalChapterCompletion() {
        listener.onLessonCompleted(new LessonCompletedEvent(1L, 1, 2, false));

        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_LESSON, 1, "LESSON:1:2");
        verify(achievementService).evaluateIncremental(1L, AchievementCodes.COMPLETE_10_LESSONS, 1, "LESSON:1:2");
        verify(achievementService, never()).evaluateIncremental(1L, AchievementCodes.FIRST_CHAPTER_COMPLETED, 1, "CHAPTER:1");

        listener.onLessonCompleted(new LessonCompletedEvent(1L, 1, 5, true));
        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_CHAPTER_COMPLETED, 1, "CHAPTER:1");
    }

    @Test
    void onBoardPracticeAndQuizAndTacticalMove_EvaluateExpectedAchievements() {
        listener.onBoardPracticeCompleted(new BoardPracticeCompletedEvent(3L, 12L));
        verify(achievementService).evaluateIncremental(3L, AchievementCodes.SOLVE_5_BOARD_PRACTICES, 1, "BOARD:12");

        listener.onQuizAnswered(new QuizAnsweredEvent(3L, 8L, false));
        verify(achievementService, never()).evaluateIncremental(3L, AchievementCodes.ANSWER_5_QUIZZES, 1, "QUIZ:8");

        listener.onQuizAnswered(new QuizAnsweredEvent(3L, 8L, true));
        verify(achievementService).evaluateIncremental(3L, AchievementCodes.ANSWER_5_QUIZZES, 1, "QUIZ:8");

        listener.onTacticalMove(new TacticalMoveEvent(3L, false));
        verify(achievementService, never()).evaluateIncremental(3L, AchievementCodes.TACTICAL_FORK, 1, "FORK");

        listener.onTacticalMove(new TacticalMoveEvent(3L, true));
        verify(achievementService).evaluateIncremental(3L, AchievementCodes.TACTICAL_FORK, 1, "FORK");
    }

    @Test
    void onGameFinished_EvaluatesParticipantsWinnerCheckmateAndRatings() {
        listener.onGameFinished(new GameFinishedEvent(
                55L, 1L, 2L, GameResult.WHITE_WINS, GameEndReason.CHECKMATE, 612, 388));

        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_MATCH, 1, "GAME:55");
        verify(achievementService).evaluateIncremental(1L, AchievementCodes.PLAY_10_MATCHES, 1, "GAME:55");
        verify(achievementService).evaluateAbsolute(1L, AchievementCodes.REACH_RATING_600, 612);

        verify(achievementService).evaluateIncremental(2L, AchievementCodes.FIRST_MATCH, 1, "GAME:55");
        verify(achievementService).evaluateIncremental(2L, AchievementCodes.PLAY_10_MATCHES, 1, "GAME:55");
        verify(achievementService).evaluateAbsolute(2L, AchievementCodes.REACH_RATING_600, 388);

        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_MULTIPLAYER_VICTORY, 1, "GAME:55");
        verify(achievementService).evaluateIncremental(1L, AchievementCodes.WIN_5_MATCHES, 1, "GAME:55");
        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_CHECKMATE, 1, "GAME:55");

        verify(achievementService, never()).evaluateIncremental(2L, AchievementCodes.FIRST_MULTIPLAYER_VICTORY, 1, "GAME:55");
    }

    @Test
    void onGameFinished_DrawDoesNotAwardVictoryOrCheckmate() {
        listener.onGameFinished(new GameFinishedEvent(
                77L, 1L, 2L, GameResult.DRAW, GameEndReason.DRAW_BY_RULE, null, null));

        verify(achievementService).evaluateIncremental(1L, AchievementCodes.FIRST_MATCH, 1, "GAME:77");
        verify(achievementService).evaluateIncremental(2L, AchievementCodes.FIRST_MATCH, 1, "GAME:77");
        verify(achievementService, never()).evaluateIncremental(1L, AchievementCodes.FIRST_MULTIPLAYER_VICTORY, 1, "GAME:77");
        verify(achievementService, never()).evaluateIncremental(2L, AchievementCodes.FIRST_MULTIPLAYER_VICTORY, 1, "GAME:77");
        verify(achievementService, never()).evaluateIncremental(1L, AchievementCodes.FIRST_CHECKMATE, 1, "GAME:77");
    }
}
