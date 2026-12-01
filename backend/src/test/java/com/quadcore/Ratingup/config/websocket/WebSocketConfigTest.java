package com.quadcore.Ratingup.config.websocket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.SimpleBrokerRegistration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.StompWebSocketEndpointRegistration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketConfigTest {

    @Mock
    private GameChannelInterceptor channelInterceptor;

    @Mock
    private MessageBrokerRegistry brokerRegistry;

    @Mock
    private SimpleBrokerRegistration simpleBrokerRegistration;

    @Mock
    private StompEndpointRegistry endpointRegistry;

    @Mock
    private StompWebSocketEndpointRegistration endpointRegistration;

    @Mock
    private ChannelRegistration channelRegistration;

    @Test
    void configuresTopicBrokerWithHeartbeatEndpointAndInboundInterceptor() {
        WebSocketConfig config = new WebSocketConfig(channelInterceptor);
        String[] origins = {"http://localhost:4200"};
        ReflectionTestUtils.setField(config, "allowedOrigins", origins);

        when(brokerRegistry.enableSimpleBroker("/topic")).thenReturn(simpleBrokerRegistration);
        when(simpleBrokerRegistration.setHeartbeatValue(any(long[].class))).thenReturn(simpleBrokerRegistration);
        when(simpleBrokerRegistration.setTaskScheduler(any())).thenReturn(simpleBrokerRegistration);
        when(endpointRegistry.addEndpoint("/ws")).thenReturn(endpointRegistration);

        config.configureMessageBroker(brokerRegistry);
        config.registerStompEndpoints(endpointRegistry);
        config.configureClientInboundChannel(channelRegistration);

        ThreadPoolTaskScheduler scheduler = config.wsHeartbeatTaskScheduler();
        assertNotNull(scheduler);
        assertEquals("ws-heartbeat-", scheduler.getThreadNamePrefix());

        verify(brokerRegistry).enableSimpleBroker("/topic");
        verify(simpleBrokerRegistration).setHeartbeatValue(new long[]{10000, 10000});
        verify(simpleBrokerRegistration).setTaskScheduler(any(ThreadPoolTaskScheduler.class));
        verify(endpointRegistry).addEndpoint("/ws");
        verify(endpointRegistration).setAllowedOrigins(origins);
        verify(channelRegistration).interceptors(channelInterceptor);
    }
}
