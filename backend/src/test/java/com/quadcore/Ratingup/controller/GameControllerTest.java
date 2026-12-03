package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.game.*;
import com.quadcore.Ratingup.enums.*;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.GameHistoryService;
import com.quadcore.Ratingup.service.GameService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GameControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private User loggedPlayer;

    @Mock
    private GameService gameService;

    @Mock
    private GameHistoryService gameHistoryService;

    @InjectMocks
    private GameController gameController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        loggedPlayer = new User();
        loggedPlayer.setId(1L);
        loggedPlayer.setNickname("PlayerOne");
        loggedPlayer.setRole(Roles.USER);

        mockMvc = MockMvcBuilders.standaloneSetup(gameController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(User.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        return loggedPlayer;
                    }
                })
                .build();
    }

    private GameStateDTO sampleState(GameStatus status) {
        return new GameStateDTO(
                10L, "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                0, "WHITE", "WHITE", status, BoardStatus.NORMAL,
                status == GameStatus.WAITING ? null : "Opponent",
                600, 0, TimeControlCategory.RAPID,
                null, null, null, 400, 400, 600_000L, 600_000L, false, null, List.of(),
                "Iniciante", status == GameStatus.WAITING ? null : "Teórico",
                status == GameStatus.WAITING ? Map.of() : Map.of("e2", List.of("e3", "e4"))
        );
    }

    @Test
    void createsJoinsAndFetchesGameState() throws Exception {
        when(gameService.createGame(eq(1L), any())).thenReturn(sampleState(GameStatus.WAITING));
        when(gameService.joinGame(10L, 1L)).thenReturn(sampleState(GameStatus.IN_PROGRESS));
        when(gameService.getState(10L, 1L)).thenReturn(sampleState(GameStatus.IN_PROGRESS));
        when(gameService.getState(999L, 1L)).thenThrow(new ResourceNotFoundException("Partida não encontrada"));

        mockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGameRequestDTO(600, 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gameId").value(10))
                .andExpect(jsonPath("$.gameStatus").value("WAITING"));

        mockMvc.perform(post("/games/10/join"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameStatus").value("IN_PROGRESS"));

        mockMvc.perform(get("/games/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opponentNickname").value("Opponent"));

        mockMvc.perform(get("/games/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void executesMovesListsTurnHistoryAndHandlesResignAndTimeout() throws Exception {
        GameEventDTO moveEvent = new GameEventDTO(
                "MOVE", 10L, 1, "e2", "e4", "fen", "BLACK",
                BoardStatus.NORMAL, GameStatus.IN_PROGRESS, null, null,
                null, null, 598_000L, 600_000L, null, null, false, Map.of("e7", List.of("e6", "e5"))
        );
        when(gameService.makeMove(eq(10L), eq(1L), any(GameMoveResquestDTO.class)))
                .thenReturn(moveEvent)
                .thenThrow(new BusinessRuleViolationException("Movimento inválido", "ILLEGAL_MOVE"));

        mockMvc.perform(post("/games/10/moves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GameMoveResquestDTO("e2", "e4", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("MOVE"))
                .andExpect(jsonPath("$.from").value("e2"))
                .andExpect(jsonPath("$.to").value("e4"));

        mockMvc.perform(post("/games/10/moves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GameMoveResquestDTO("e2", "e5", null))))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("ILLEGAL_MOVE"));

        List<GameMoveResponseDTO> history = List.of(new GameMoveResponseDTO(
                1, 1L, "WHITE", "e2", "e4", null, "e2e4", "fen", 2000L, 598_000L, LocalDateTime.now()));
        when(gameService.listMoves(10L, 1L)).thenReturn(history);
        when(gameService.listMoves(11L, 1L))
                .thenThrow(new UnauthorizedOperationException("Você não participa desta partida"));

        mockMvc.perform(get("/games/10/moves"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].uci").value("e2e4"));

        mockMvc.perform(get("/games/11/moves"))
                .andExpect(status().isForbidden());

        GameEventDTO resignEvent = new GameEventDTO(
                "RESIGNED", 10L, 1, null, null, "fen", "BLACK",
                BoardStatus.NORMAL, GameStatus.FINISHED, GameResult.BLACK_WINS, GameEndReason.RESIGNATION,
                -15, 15, 598_000L, 600_000L, null, null, false, Map.of()
        );
        when(gameService.resign(10L, 1L)).thenReturn(resignEvent);

        mockMvc.perform(post("/games/10/resign"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endReason").value("RESIGNATION"));

        when(gameService.claimTimeout(10L, 1L))
                .thenThrow(new BusinessRuleViolationException("O tempo do jogador ainda não esgotou", "TIME_NOT_EXPIRED"));

        mockMvc.perform(post("/games/10/timeout"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("TIME_NOT_EXPIRED"));
    }

    @Test
    void listsFinishedGameHistoryAndCategoryLeaderboard() throws Exception {
        GameHistoryItemDTO historyItem = new GameHistoryItemDTO(
                10L, 2L, "Kasparov", "WHITE", GameResult.WHITE_WINS, GameEndReason.CHECKMATE,
                TimeControlCategory.RAPID, 600, 0, 400, 20, 32,
                LocalDateTime.now().minusMinutes(10), LocalDateTime.now()
        );
        when(gameHistoryService.getMyHistory(1L, TimeControlCategory.RAPID, 0, 20))
                .thenReturn(new PageImpl<>(List.of(historyItem), PageRequest.of(0, 20), 1));

        LeaderboardEntryDTO rankItem = new LeaderboardEntryDTO(
                1, 2L, "Kasparov", null, 1800, 40, 30, 5, 5, SkillLevel.EXPERT
        );
        when(gameHistoryService.getLeaderboard(TimeControlCategory.RAPID, 0, 20))
                .thenReturn(new PageImpl<>(List.of(rankItem), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/games/history").param("category", "RAPID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].opponentNickname").value("Kasparov"))
                .andExpect(jsonPath("$.content[0].myRatingChange").value(20));

        mockMvc.perform(get("/games/ranking").param("category", "RAPID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].rank").value(1))
                .andExpect(jsonPath("$.content[0].nickname").value("Kasparov"));
    }
}
