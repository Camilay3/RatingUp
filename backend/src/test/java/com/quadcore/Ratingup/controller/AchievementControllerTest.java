package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.UpdateActiveTitleRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AchievementService;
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
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AchievementControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AchievementService achievementService;

    @InjectMocks
    private AchievementController achievementController;

    private User mockedUser;

    @BeforeEach
    void setUp() {
        mockedUser = new User();
        mockedUser.setId(1L);
        mockedUser.setEmail("player@test.com");

        mockMvc = MockMvcBuilders.standaloneSetup(achievementController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(User.class);
                    }

                    @Override
                    public Object resolveArgument(
                            MethodParameter parameter,
                            ModelAndViewContainer mavContainer,
                            NativeWebRequest webRequest,
                            WebDataBinderFactory binderFactory
                    ) {
                        return mockedUser;
                    }
                })
                .build();
    }

    @Test
    void getAllAchievements_ShouldReturnCatalog() throws Exception {
        AchievementResponseDTO dto = new AchievementResponseDTO(
                1L,
                "FIRST_LOGIN",
                "Primeiro Login",
                "Realize seu primeiro acesso à plataforma RatingUp",
                AchievementCategory.CONSISTENCY,
                AchievementType.ONE_SHOT,
                1,
                25,
                null
        );
        when(achievementService.listAchievements(null, null)).thenReturn(List.of(dto));

        mockMvc.perform(get("/achievement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FIRST_LOGIN"))
                .andExpect(jsonPath("$[0].title").value("Primeiro Login"))
                .andExpect(jsonPath("$[0].category").value("CONSISTENCY"))
                .andExpect(jsonPath("$[0].type").value("ONE_SHOT"))
                .andExpect(jsonPath("$[0].targetValue").value(1))
                .andExpect(jsonPath("$[0].rewardExperience").value(25));
    }

    @Test
    void getAllAchievements_WithCategoryAndTypeFilters_ShouldDelegateFilters() throws Exception {
        when(achievementService.listAchievements(AchievementCategory.THEORETICAL, null)).thenReturn(List.of());
        when(achievementService.listAchievements(AchievementCategory.CONSISTENCY, AchievementType.ONE_SHOT))
                .thenReturn(List.of());

        mockMvc.perform(get("/achievement").param("category", "THEORETICAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(achievementService).listAchievements(AchievementCategory.THEORETICAL, null);

        mockMvc.perform(get("/achievement")
                        .param("category", "CONSISTENCY")
                        .param("type", "ONE_SHOT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(achievementService).listAchievements(AchievementCategory.CONSISTENCY, AchievementType.ONE_SHOT);
    }

    @Test
    void getAchievementByCode_ShouldReturn200Or404() throws Exception {
        AchievementResponseDTO dto = new AchievementResponseDTO(
                2L,
                "FIRST_MATCH",
                "Primeira Partida",
                "Jogue uma partida pela primeira vez",
                AchievementCategory.CONSISTENCY,
                AchievementType.ONE_SHOT,
                1,
                50,
                null
        );
        when(achievementService.getAchievementByCode("FIRST_MATCH")).thenReturn(dto);
        when(achievementService.getAchievementByCode("INEXISTENTE"))
                .thenThrow(new ResourceNotFoundException("Conquista não encontrada.", "ACHIEVEMENT_NOT_FOUND"));

        mockMvc.perform(get("/achievement/FIRST_MATCH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("FIRST_MATCH"))
                .andExpect(jsonPath("$.title").value("Primeira Partida"));

        mockMvc.perform(get("/achievement/INEXISTENTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACHIEVEMENT_NOT_FOUND"));
    }

    @Test
    void getMyUserAchievement_ShouldSerializeLowercaseTitleAndReturn401WhenUnauthenticated() throws Exception {
        UserAchievementResponseDTO dto = new UserAchievementResponseDTO(
                10L,
                "COMPLETE_10_LESSONS",
                "Enxadrista Focado",
                "Conclua 10 lições teóricas do livro",
                AchievementCategory.THEORETICAL,
                AchievementType.INCREMENTAL,
                10,
                10,
                100,
                true,
                LocalDateTime.of(2026, 12, 2, 15, 0),
                200,
                "Teórico"
        );
        when(achievementService.getUserAchievements(1L, false, null)).thenReturn(List.of(dto));
        when(achievementService.getUserAchievements(1L, true, AchievementCategory.THEORETICAL)).thenReturn(List.of(dto));

        mockMvc.perform(get("/achievement/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].achievementId").value(10))
                .andExpect(jsonPath("$[0].title").value("Enxadrista Focado"))
                .andExpect(jsonPath("$[0].progressPercentage").value(100))
                .andExpect(jsonPath("$[0].isCompleted").value(true))
                .andExpect(jsonPath("$[0].rewardTitle").value("Teórico"));

        mockMvc.perform(get("/achievement/me")
                        .param("onlyCompleted", "true")
                        .param("category", "THEORETICAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("COMPLETE_10_LESSONS"));
        verify(achievementService).getUserAchievements(1L, true, AchievementCategory.THEORETICAL);

        mockedUser = null;
        mockMvc.perform(get("/achievement/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOtherUserAchievement_ShouldRespectFiltersAndReturn404WhenMissing() throws Exception {
        when(achievementService.getOtherUserAchievements(2L, true, null)).thenReturn(List.of());
        when(achievementService.getOtherUserAchievements(2L, false, AchievementCategory.CONSISTENCY))
                .thenReturn(List.of());
        when(achievementService.getOtherUserAchievements(999L, true, null))
                .thenThrow(new ResourceNotFoundException("Usuário não encontrado.", "USER_NOT_FOUND"));

        mockMvc.perform(get("/achievement/users/2"))
                .andExpect(status().isOk());
        verify(achievementService).getOtherUserAchievements(2L, true, null);

        mockMvc.perform(get("/achievement/users/2")
                        .param("onlyCompleted", "false")
                        .param("category", "CONSISTENCY"))
                .andExpect(status().isOk());
        verify(achievementService).getOtherUserAchievements(2L, false, AchievementCategory.CONSISTENCY);

        mockMvc.perform(get("/achievement/users/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void getMyUnlockedTitles_ShouldReturnUnlockedTitlesAndRequireAuth() throws Exception {
        when(achievementService.getUnlockedTitles(1L)).thenReturn(List.of("Iniciante", "Teórico"));

        mockMvc.perform(get("/achievement/me/titles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("Iniciante"))
                .andExpect(jsonPath("$[1]").value("Teórico"));

        mockedUser = null;
        mockMvc.perform(get("/achievement/me/titles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateMyActiveTitle_ShouldUpdateOrValidateBusinessRules() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        ProfileResponseDTO updated = new ProfileResponseDTO(
                1L, "Jogador", "nick", "player@test.com", "11999999999",
                Roles.USER, LocalDateTime.of(2026, 12, 1, 10, 0), null, 100, true, false, null, "Teórico"
        );
        when(achievementService.updateActiveTitle(1L, "Teórico")).thenReturn(updated);
        when(achievementService.updateActiveTitle(1L, "Estrategista"))
                .thenThrow(new BusinessRuleViolationException("Você ainda não desbloqueou este título.", "TITLE_NOT_UNLOCKED"));

        mockMvc.perform(patch("/achievement/me/title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateActiveTitleRequestDTO("Teórico"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTitle").value("Teórico"));

        mockMvc.perform(patch("/achievement/me/title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateActiveTitleRequestDTO("Estrategista"))))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("TITLE_NOT_UNLOCKED"));

        mockMvc.perform(patch("/achievement/me/title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }
}
