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
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AchievementEventListener {

    private final AchievementService achievementService;

    @EventListener
    public void onUserLoggedIn(UserLoggedInEvent event) {
        if (event == null || event.userId() == null) {
            return;
        }
        achievementService.evaluateIncremental(event.userId(), AchievementCodes.FIRST_LOGIN, 1, "LOGIN");
    }

    @EventListener
    public void onLessonCompleted(LessonCompletedEvent event) {
        if (event == null || event.userId() == null) {
            return;
        }
        String lessonKey = "LESSON:" + event.chapter() + ":" + event.subtopic();
        achievementService.evaluateIncremental(event.userId(), AchievementCodes.FIRST_LESSON, 1, lessonKey);
        achievementService.evaluateIncremental(event.userId(), AchievementCodes.COMPLETE_10_LESSONS, 1, lessonKey);

        if (event.chapterCompleted()) {
            achievementService.evaluateIncremental(
                    event.userId(),
                    AchievementCodes.FIRST_CHAPTER_COMPLETED,
                    1,
                    "CHAPTER:" + event.chapter()
            );
        }
    }

    @EventListener
    public void onBoardPracticeCompleted(BoardPracticeCompletedEvent event) {
        if (event == null || event.userId() == null || event.subtopicId() == null) {
            return;
        }
        achievementService.evaluateIncremental(
                event.userId(),
                AchievementCodes.SOLVE_5_BOARD_PRACTICES,
                1,
                "BOARD:" + event.subtopicId()
        );
    }

    @EventListener
    public void onQuizAnswered(QuizAnsweredEvent event) {
        if (event == null || event.userId() == null || event.subtopicId() == null || !event.correct()) {
            return;
        }
        achievementService.evaluateIncremental(
                event.userId(),
                AchievementCodes.ANSWER_5_QUIZZES,
                1,
                "QUIZ:" + event.subtopicId()
        );
    }

    @EventListener
    public void onTacticalMove(TacticalMoveEvent event) {
        if (event == null || event.userId() == null || !event.forkExecuted()) {
            return;
        }
        achievementService.evaluateIncremental(event.userId(), AchievementCodes.TACTICAL_FORK, 1, "FORK");
    }

    @EventListener
    public void onGameFinished(GameFinishedEvent event) {
        if (event == null || event.gameId() == null) {
            return;
        }
        String gameKey = "GAME:" + event.gameId();

        evaluateGameParticipant(event.whitePlayerId(), event.whiteRatingAfter(), gameKey);
        evaluateGameParticipant(event.blackPlayerId(), event.blackRatingAfter(), gameKey);

        Long winnerId = resolveWinnerId(event);
        if (winnerId != null) {
            achievementService.evaluateIncremental(
                    winnerId, AchievementCodes.FIRST_MULTIPLAYER_VICTORY, 1, gameKey);
            achievementService.evaluateIncremental(
                    winnerId, AchievementCodes.WIN_5_MATCHES, 1, gameKey);

            if (event.endReason() == GameEndReason.CHECKMATE) {
                achievementService.evaluateIncremental(
                        winnerId, AchievementCodes.FIRST_CHECKMATE, 1, gameKey);
            }
        }
    }

    private void evaluateGameParticipant(Long playerId, Integer ratingAfter, String gameKey) {
        if (playerId == null) {
            return;
        }
        achievementService.evaluateIncremental(playerId, AchievementCodes.FIRST_MATCH, 1, gameKey);
        achievementService.evaluateIncremental(playerId, AchievementCodes.PLAY_10_MATCHES, 1, gameKey);

        if (ratingAfter != null) {
            achievementService.evaluateAbsolute(playerId, AchievementCodes.REACH_RATING_600, ratingAfter);
        }
    }

    private Long resolveWinnerId(GameFinishedEvent event) {
        if (event.result() == GameResult.WHITE_WINS) {
            return event.whitePlayerId();
        }
        if (event.result() == GameResult.BLACK_WINS) {
            return event.blackPlayerId();
        }
        return null;
    }
}
