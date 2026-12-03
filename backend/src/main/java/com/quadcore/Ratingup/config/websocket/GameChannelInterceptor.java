package com.quadcore.Ratingup.config.websocket;

import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GameService;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class GameChannelInterceptor implements ChannelInterceptor {
    private static final Pattern GAME_TOPIC = Pattern.compile("^/topic/game/(\\d+)$");
    private static final Pattern MATCHMAKING_TOPIC = Pattern.compile("^/topic/matchmaking/(\\d+)$");
    private final GameService gameService;

    public GameChannelInterceptor(@Lazy GameService gameService) {
        this.gameService = gameService;
    }

    @Override
    public @Nullable Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = StompHeaderAccessor.wrap(message);

        if (StompCommand.SEND.equals(acc.getCommand())) {
            throw new MessagingException("Envie um lance pela API REST");
        }
        if (StompCommand.SUBSCRIBE.equals(acc.getCommand())) {
            String destination = acc.getDestination();
            User user = extractUser(acc);
            if (!isSubscriptionAllowed(destination, user)) {
                throw new MessagingException("Subscrição negada");
            }
        }
        return message;
    }

    private boolean isSubscriptionAllowed(String destination, User user) {
        if (destination == null || user == null) return false;

        Long gameId = extractId(GAME_TOPIC, destination);
        if (gameId != null) {
            return gameService.isParticipant(gameId, user.getId());
        }

        Long targetUserId = extractId(MATCHMAKING_TOPIC, destination);
        if (targetUserId != null) {
            return targetUserId.equals(user.getId());
        }

        return false;
    }

    private Long extractId(Pattern pattern, String destination) {
        Matcher m = pattern.matcher(destination);
        return m.matches() ? Long.valueOf(m.group(1)) : null;
    }

    private User extractUser(StompHeaderAccessor acc) {
        if (acc.getUser() instanceof Authentication auth && auth.getPrincipal() instanceof User u) {
            return u;
        }
        return null;
    }
}
