package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.book.AdminSubtopicRequestDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicResponseDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicUpdateRequestDTO;
import com.quadcore.Ratingup.dto.book.SubtopicReorderRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.enums.SubtopicType;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminSubtopicService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminSubtopicControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AdminSubtopicService adminSubtopicService;

    @InjectMocks
    private AdminSubtopicController adminSubtopicController;

    private ObjectMapper objectMapper;
    private User mockedAdmin;
    private AdminSubtopicResponseDTO sampleSubtopic;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        mockedAdmin = new User();
        mockedAdmin.setId(1L);
        mockedAdmin.setEmail("admin@test.com");
        mockedAdmin.setRole(Roles.ADMIN);
        mockedAdmin.setActive(true);
        mockedAdmin.setBlocked(false);

        sampleSubtopic = new AdminSubtopicResponseDTO(
                10L, 1L, "Introdução ao Xadrez", "O Tabuleiro", SubtopicType.BOARD, 1, null, null);

        mockMvc = MockMvcBuilders.standaloneSetup(adminSubtopicController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(User.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        return mockedAdmin;
                    }
                })
                .build();
    }

    @Test
    void listSubtopics_ShouldReturn200_WithoutFilter() throws Exception {
        Mockito.when(adminSubtopicService.listSubtopics(null, mockedAdmin)).thenReturn(List.of(sampleSubtopic));

        mockMvc.perform(get("/admin/subtopicos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Subtópicos listados com sucesso"))
                .andExpect(jsonPath("$.data[0].title").value("O Tabuleiro"))
                .andExpect(jsonPath("$.data[0].type").value("BOARD"));
    }

    @Test
    void listSubtopics_ShouldReturn200_WithChapterFilter() throws Exception {
        Mockito.when(adminSubtopicService.listSubtopics(1L, mockedAdmin)).thenReturn(List.of(sampleSubtopic));

        mockMvc.perform(get("/admin/subtopicos").param("chapterId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data[0].chapterId").value(1));
    }

    @Test
    void getSubtopicById_ShouldReturn200() throws Exception {
        Mockito.when(adminSubtopicService.getSubtopicById(10L, mockedAdmin)).thenReturn(sampleSubtopic);

        mockMvc.perform(get("/admin/subtopicos/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(10));
    }

    @Test
    void getSubtopicById_ShouldReturn404_WhenNotFound() throws Exception {
        Mockito.when(adminSubtopicService.getSubtopicById(99L, mockedAdmin))
                .thenThrow(new ResourceNotFoundException("Subtópico não encontrado"));

        mockMvc.perform(get("/admin/subtopicos/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createSubtopic_ShouldReturn201() throws Exception {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(
                1L, "Movimento do Cavalo", SubtopicType.BOARD, 2);
        AdminSubtopicResponseDTO created = new AdminSubtopicResponseDTO(
                20L, 1L, "Introdução ao Xadrez", "Movimento do Cavalo", SubtopicType.BOARD, 2, null, null);

        Mockito.when(adminSubtopicService.createSubtopic(any(AdminSubtopicRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(created);

        mockMvc.perform(post("/admin/subtopicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Subtópico criado com sucesso"))
                .andExpect(jsonPath("$.data.title").value("Movimento do Cavalo"));
    }

    @Test
    void createSubtopic_ShouldReturn400_WhenValidationFails() throws Exception {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(null, "Ab", null, 0);

        mockMvc.perform(post("/admin/subtopicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createSubtopic_ShouldReturn409_WhenTitleConflicts() throws Exception {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(
                1L, "O Tabuleiro", SubtopicType.BOARD, null);

        Mockito.when(adminSubtopicService.createSubtopic(any(AdminSubtopicRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ConflictException(
                        "Já existe um subtópico com este título neste capítulo",
                        List.of("Título já cadastrado no capítulo")));

        mockMvc.perform(post("/admin/subtopicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateSubtopic_ShouldReturn200() throws Exception {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(
                "Tabuleiro Atualizado", SubtopicType.MULTIPLE_CHOICE, 1, 2L);
        AdminSubtopicResponseDTO updated = new AdminSubtopicResponseDTO(
                10L, 2L, "Capítulo 2", "Tabuleiro Atualizado", SubtopicType.MULTIPLE_CHOICE, 1, null, null);

        Mockito.when(adminSubtopicService.updateSubtopic(eq(10L), any(AdminSubtopicUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(updated);

        mockMvc.perform(put("/admin/subtopicos/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Subtópico atualizado com sucesso"))
                .andExpect(jsonPath("$.data.title").value("Tabuleiro Atualizado"))
                .andExpect(jsonPath("$.data.type").value("MULTIPLE_CHOICE"))
                .andExpect(jsonPath("$.data.chapterId").value(2));
    }

    @Test
    void updateSubtopic_ShouldReturn400_WhenValidationFails() throws Exception {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO("Ab", null, 0, null);

        mockMvc.perform(put("/admin/subtopicos/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateSubtopic_ShouldReturn404_WhenNotFound() throws Exception {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO("Título Válido", null, null, null);

        Mockito.when(adminSubtopicService.updateSubtopic(eq(99L), any(AdminSubtopicUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ResourceNotFoundException("Subtópico não encontrado"));

        mockMvc.perform(put("/admin/subtopicos/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateSubtopic_ShouldReturn422_WhenOrderInvalid() throws Exception {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(null, null, 99, null);

        Mockito.when(adminSubtopicService.updateSubtopic(eq(10L), any(AdminSubtopicUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new BusinessRuleViolationException("Ordem inválida"));

        mockMvc.perform(put("/admin/subtopicos/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(422));
    }

    @Test
    void deleteSubtopic_ShouldReturn200() throws Exception {
        Mockito.doNothing().when(adminSubtopicService).deleteSubtopic(10L, mockedAdmin);

        mockMvc.perform(delete("/admin/subtopicos/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Subtópico excluído com sucesso"));
    }

    @Test
    void deleteSubtopic_ShouldReturn404_WhenNotFound() throws Exception {
        Mockito.doThrow(new ResourceNotFoundException("Subtópico não encontrado"))
                .when(adminSubtopicService).deleteSubtopic(99L, mockedAdmin);

        mockMvc.perform(delete("/admin/subtopicos/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteSubtopic_ShouldReturn403_WhenUnauthorized() throws Exception {
        Mockito.doThrow(new UnauthorizedOperationException("Apenas administradores podem realizar esta operação"))
                .when(adminSubtopicService).deleteSubtopic(10L, mockedAdmin);

        mockMvc.perform(delete("/admin/subtopicos/10"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reorderSubtopics_ShouldReturn200() throws Exception {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(20L, 10L));
        List<AdminSubtopicResponseDTO> reordered = List.of(
                new AdminSubtopicResponseDTO(20L, 1L, "Cap 1", "Sub 2", SubtopicType.BOARD, 1, null, null),
                new AdminSubtopicResponseDTO(10L, 1L, "Cap 1", "Sub 1", SubtopicType.MULTIPLE_CHOICE, 2, null, null)
        );

        Mockito.when(adminSubtopicService.reorderSubtopics(any(SubtopicReorderRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(reordered);

        mockMvc.perform(patch("/admin/subtopicos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Subtópicos reordenados com sucesso"))
                .andExpect(jsonPath("$.data[0].id").value(20))
                .andExpect(jsonPath("$.data[0].displayOrder").value(1));
    }

    @Test
    void reorderSubtopics_ShouldReturn400_WhenListIsEmpty() throws Exception {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of());

        mockMvc.perform(patch("/admin/subtopicos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reorderSubtopics_ShouldReturn422_WhenBusinessRuleViolated() throws Exception {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(10L, 10L));

        Mockito.when(adminSubtopicService.reorderSubtopics(any(SubtopicReorderRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new BusinessRuleViolationException("A lista contém IDs de subtópicos duplicados"));

        mockMvc.perform(patch("/admin/subtopicos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(422));
    }
}
