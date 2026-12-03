package com.quadcore.Ratingup.config.websocket;

import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GameService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameChannelInterceptorTest {

    @Mock
    private GameService gameService;

    @Mock
    private MessageChannel channel;

    private GameChannelInterceptor interceptor;
    private User player;

    @BeforeEach
    void setUp() {
        interceptor = new GameChannelInterceptor(gameService);
        player = new User();
        player.setId(7L);
    }

    private Message<byte[]> stompMessage(StompCommand command, String destination, User user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (destination != null) accessor.setDestination(destination);
        if (user != null) {
            accessor.setUser(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void allowsSubscribeToOwnMatchmakingAndParticipatedGameTopics() {
        when(gameService.isParticipant(12L, 7L)).thenReturn(true);

        assertNotNull(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/matchmaking/7", player), channel));
        assertNotNull(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/game/12", player), channel));
    }

    @Test
    void rejectsUnauthorizedSubscriptionsAndStompSend() {
        when(gameService.isParticipant(99L, 7L)).thenReturn(false);

        assertThrows(MessagingException.class, () ->
                interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/matchmaking/8", player), channel));
        assertThrows(MessagingException.class, () ->
                interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/game/99", player), channel));
        assertThrows(MessagingException.class, () ->
                interceptor.preSend(stompMessage(StompCommand.SEND, "/topic/game/12", player), channel));
    }
}
