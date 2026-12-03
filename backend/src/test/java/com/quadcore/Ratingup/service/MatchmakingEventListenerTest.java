package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.MatchmakingNotificationDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.event.MatchFoundEvent;
import com.quadcore.Ratingup.event.MatchmakingExpiredEvent;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.GameRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchmakingEventListenerTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private GameRepository gameRepository;

    @Mock
    private UserRepository userRepository;

    private MatchmakingEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new MatchmakingEventListener(messagingTemplate, gameRepository, userRepository);
    }

    @Test
    void notifiesBothPlayersWithTheirColorAndOpponentNicknameOnMatchFound() {
        Game game = new Game();
        game.setId(42L);
        game.setWhitePlayerId(10L);
        game.setBlackPlayerId(20L);
        game.applyTimeControl(new TimeControlDTO(300, 2));

        User white = new User();
        white.setId(10L);
        white.setNickname("Capablanca");
        white.setAvatarurl("/avatars/capablanca.png");
        User black = new User();
        black.setId(20L);
        black.setNickname("Alekhine");
        black.setAvatarurl("/avatars/alekhine.png");

        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(userRepository.findById(10L)).thenReturn(Optional.of(white));
        when(userRepository.findById(20L)).thenReturn(Optional.of(black));

        listener.onMatchFound(new MatchFoundEvent(100L, 200L, 20L, 10L, 42L, new TimeControlDTO(300, 2)));

        verify(messagingTemplate).convertAndSend(
                "/topic/matchmaking/10",
                new MatchmakingNotificationDTO(
                        "MATCH_FOUND", 200L, 42L, MatchmakingStatus.MATCHED,
                        "WHITE", "Alekhine", "/avatars/alekhine.png", TimeControlCategory.BLITZ, 300, 2
                )
        );
        verify(messagingTemplate).convertAndSend(
                "/topic/matchmaking/20",
                new MatchmakingNotificationDTO(
                        "MATCH_FOUND", 100L, 42L, MatchmakingStatus.MATCHED,
                        "BLACK", "Capablanca", "/avatars/capablanca.png", TimeControlCategory.BLITZ, 300, 2
                )
        );
    }

    @Test
    void notifiesPlayerWhenQueueEntryExpires() {
        listener.onMatchmakingExpired(new MatchmakingExpiredEvent(15L, 7L, new TimeControlDTO(600, 0)));

        verify(messagingTemplate).convertAndSend(
                "/topic/matchmaking/7",
                new MatchmakingNotificationDTO(
                        "QUEUE_EXPIRED", 15L, null, MatchmakingStatus.EXPIRED,
                        null, null, null, TimeControlCategory.RAPID, 600, 0
                )
        );
    }
}
