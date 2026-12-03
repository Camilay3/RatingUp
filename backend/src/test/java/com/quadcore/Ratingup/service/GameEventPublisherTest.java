package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.GameEventDTO;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.enums.GameStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GameEventPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private GameEventPublisher publisher;

    @Test
    void publishesEventsToExclusiveGameTopic() {
        GameEventDTO event = new GameEventDTO(
                "MOVE", 33L, 1, "e2", "e4",
                "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1",
                "BLACK", BoardStatus.NORMAL, GameStatus.IN_PROGRESS,
                null, null, null, null, 600_000L, 600_000L, null, null, false, Map.of()
        );

        publisher.publish(33L, event);

        verify(messagingTemplate).convertAndSend("/topic/game/33", event);
    }
}
