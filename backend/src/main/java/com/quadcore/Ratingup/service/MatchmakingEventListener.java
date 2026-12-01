package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.MatchmakingNotificationDTO;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.event.MatchFoundEvent;
import com.quadcore.Ratingup.event.MatchmakingExpiredEvent;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.GameRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class MatchmakingEventListener {

    private final SimpMessagingTemplate messagingTemplate;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMatchFound(MatchFoundEvent event) {
        Game game = gameRepository.findById(event.gameId()).orElse(null);
        if (game == null) {
            return;
        }

        Long whiteId = game.getWhitePlayerId();
        Long blackId = game.getBlackPlayerId();
        String whiteNickname = nickname(whiteId);
        String blackNickname = nickname(blackId);

        Long whiteQueueEntryId = event.firstUserId().equals(whiteId)
                ? event.firstQueueEntryId()
                : event.secondQueueEntryId();
        Long blackQueueEntryId = event.firstUserId().equals(blackId)
                ? event.firstQueueEntryId()
                : event.secondQueueEntryId();

        MatchmakingNotificationDTO whitePayload = new MatchmakingNotificationDTO(
                "MATCH_FOUND",
                whiteQueueEntryId,
                game.getId(),
                MatchmakingStatus.MATCHED,
                "WHITE",
                blackNickname,
                game.getTimeControlCategory(),
                game.getInitialTimeSeconds(),
                game.getIncrementSeconds()
        );
        MatchmakingNotificationDTO blackPayload = new MatchmakingNotificationDTO(
                "MATCH_FOUND",
                blackQueueEntryId,
                game.getId(),
                MatchmakingStatus.MATCHED,
                "BLACK",
                whiteNickname,
                game.getTimeControlCategory(),
                game.getInitialTimeSeconds(),
                game.getIncrementSeconds()
        );

        messagingTemplate.convertAndSend("/topic/matchmaking/" + whiteId, whitePayload);
        messagingTemplate.convertAndSend("/topic/matchmaking/" + blackId, blackPayload);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMatchmakingExpired(MatchmakingExpiredEvent event) {
        MatchmakingNotificationDTO payload = new MatchmakingNotificationDTO(
                "QUEUE_EXPIRED",
                event.queueEntryId(),
                null,
                MatchmakingStatus.EXPIRED,
                null,
                null,
                event.timeControl().category(),
                event.timeControl().initialSeconds(),
                event.timeControl().incrementSeconds()
        );
        messagingTemplate.convertAndSend("/topic/matchmaking/" + event.userId(), payload);
    }

    private String nickname(Long userId) {
        return userRepository.findById(userId)
                .map(User::getNickname)
                .orElse("Jogador");
    }
}
