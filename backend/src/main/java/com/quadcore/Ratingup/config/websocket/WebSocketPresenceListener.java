package com.quadcore.Ratingup.config.websocket;

import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GamePresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class WebSocketPresenceListener {

    private static final Pattern GAME_TOPIC = Pattern.compile("^/topic/game/(\\d+)$");

    private final GamePresenceService gamePresenceService;

    @EventListener
    public void handleSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Long gameId = extractGameId(accessor.getDestination());
        User user = extractUser(accessor);
        if (gameId != null && user != null) {
            gamePresenceService.registerSession(
                    gameId, user.getId(), accessor.getSessionId(), accessor.getSubscriptionId());
        }
    }

    @EventListener
    public void handleUnsubscribe(SessionUnsubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        gamePresenceService.unregisterSubscription(accessor.getSessionId(), accessor.getSubscriptionId());
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        gamePresenceService.unregisterSession(event.getSessionId());
    }

    private Long extractGameId(String destination) {
        if (destination == null) {
            return null;
        }
        Matcher matcher = GAME_TOPIC.matcher(destination);
        return matcher.matches() ? Long.valueOf(matcher.group(1)) : null;
    }

    private User extractUser(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof Authentication auth && auth.getPrincipal() instanceof User user) {
            return user;
        }
        return null;
    }
}
