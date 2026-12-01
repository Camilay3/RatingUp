package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.game.MatchmakingJoinRequestDTO;
import com.quadcore.Ratingup.dto.game.MatchmakingQueueResponseDTO;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.MatchmakingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MatchmakingControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private User mockedPlayer;

    @Mock
    private MatchmakingService matchmakingService;

    @InjectMocks
    private MatchmakingController matchmakingController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        mockedPlayer = new User();
        mockedPlayer.setId(1L);
        mockedPlayer.setEmail("player@test.com");
        mockedPlayer.setNickname("PlayerOne");
        mockedPlayer.setRole(Roles.USER);

        mockMvc = MockMvcBuilders.standaloneSetup(matchmakingController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(User.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        return mockedPlayer;
                    }
                })
                .build();
    }

    @Test
    void joinReturnsQueueEntryAndRejectsInvalidTimeControl() throws Exception {
        MatchmakingQueueResponseDTO response = new MatchmakingQueueResponseDTO(
                10L, MatchmakingStatus.WAITING, 300, 2, TimeControlCategory.BLITZ, 420, null, LocalDateTime.now());
        when(matchmakingService.joinQueue(eq(1L), any(MatchmakingJoinRequestDTO.class))).thenReturn(response);

        mockMvc.perform(post("/games/matchmaking/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MatchmakingJoinRequestDTO(300, 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queueEntryId").value(10))
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.timeControlCategory").value("BLITZ"));

        mockMvc.perform(post("/games/matchmaking/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MatchmakingJoinRequestDTO(5, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void leaveReturnsNoContentOrNotFound() throws Exception {
        mockMvc.perform(delete("/games/matchmaking/leave"))
                .andExpect(status().isNoContent());

        doThrow(new ResourceNotFoundException("Você não está na fila de matchmaking"))
                .when(matchmakingService).leaveQueue(1L);

        mockMvc.perform(delete("/games/matchmaking/leave"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Você não está na fila de matchmaking"));
    }

    @Test
    void statusReturnsEntryOrNoContent() throws Exception {
        MatchmakingQueueResponseDTO waiting = new MatchmakingQueueResponseDTO(
                11L, MatchmakingStatus.WAITING, 600, 0, TimeControlCategory.RAPID, 400, null, LocalDateTime.now());
        when(matchmakingService.getQueueStatus(1L))
                .thenReturn(Optional.of(waiting))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/games/matchmaking/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queueEntryId").value(11));

        mockMvc.perform(get("/games/matchmaking/status"))
                .andExpect(status().isNoContent());
    }
}
