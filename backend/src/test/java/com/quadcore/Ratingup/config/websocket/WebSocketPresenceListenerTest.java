package com.quadcore.Ratingup.config.websocket;

import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GamePresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class WebSocketPresenceListenerTest {

    @Mock
    private GamePresenceService gamePresenceService;

    private WebSocketPresenceListener listener;
    private User user;

    @BeforeEach
    void setUp() {
        listener = new WebSocketPresenceListener(gamePresenceService);
        user = new User();
        user.setId(9L);
    }

    private Message<byte[]> stompMessage(StompCommand command, String destination, String sessionId, String subId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId(sessionId);
        if (destination != null) accessor.setDestination(destination);
        if (subId != null) accessor.setSubscriptionId(subId);
        accessor.setUser(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void forwardsGameSubscribeUnsubscribeAndDisconnectEvents() {
        listener.handleSubscribe(new SessionSubscribeEvent(
                this, stompMessage(StompCommand.SUBSCRIBE, "/topic/game/44", "sess-1", "sub-1")));
        verify(gamePresenceService).registerSession(44L, 9L, "sess-1", "sub-1");

        listener.handleUnsubscribe(new SessionUnsubscribeEvent(
                this, stompMessage(StompCommand.UNSUBSCRIBE, null, "sess-1", "sub-1")));
        verify(gamePresenceService).unregisterSubscription("sess-1", "sub-1");

        listener.handleDisconnect(new SessionDisconnectEvent(
                this, stompMessage(StompCommand.DISCONNECT, null, "sess-1", null), "sess-1", CloseStatus.NORMAL));
        verify(gamePresenceService).unregisterSession("sess-1");
    }

    @Test
    void ignoresNonGameSubscriptions() {
        listener.handleSubscribe(new SessionSubscribeEvent(
                this, stompMessage(StompCommand.SUBSCRIBE, "/topic/matchmaking/9", "sess-2", "sub-2")));

        verifyNoInteractions(gamePresenceService);
    }
}
