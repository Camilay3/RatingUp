package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.book.ChapterReorderRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterResponseDTO;
import com.quadcore.Ratingup.dto.book.ChapterUpdateRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.ChapterService;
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
class ChapterControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ChapterService chapterService;

    @InjectMocks
    private ChapterController chapterController;

    private ObjectMapper objectMapper;
    private User mockedAdmin;
    private ChapterResponseDTO sampleChapter;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        mockedAdmin = new User();
        mockedAdmin.setId(1L);
        mockedAdmin.setEmail("admin@test.com");
        mockedAdmin.setRole(Roles.ADMIN);
        mockedAdmin.setActive(true);
        mockedAdmin.setBlocked(false);

        sampleChapter = new ChapterResponseDTO(1L, "Introdução ao Xadrez", "Conceitos iniciais", 1, 2L);

        mockMvc = MockMvcBuilders.standaloneSetup(chapterController)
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
    void listChapters_ShouldReturn200() throws Exception {
        Mockito.when(chapterService.listChapters(mockedAdmin)).thenReturn(List.of(sampleChapter));

        mockMvc.perform(get("/admin/capitulos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Capítulos listados com sucesso"))
                .andExpect(jsonPath("$.data[0].title").value("Introdução ao Xadrez"))
                .andExpect(jsonPath("$.data[0].subtopicsCount").value(2));
    }

    @Test
    void getChapterById_ShouldReturn200() throws Exception {
        Mockito.when(chapterService.getChapterById(1L, mockedAdmin)).thenReturn(sampleChapter);

        mockMvc.perform(get("/admin/capitulos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void getChapterById_ShouldReturn404_WhenNotFound() throws Exception {
        Mockito.when(chapterService.getChapterById(99L, mockedAdmin))
                .thenThrow(new ResourceNotFoundException("Capítulo não encontrado"));

        mockMvc.perform(get("/admin/capitulos/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createChapter_ShouldReturn201() throws Exception {
        ChapterRequestDTO dto = new ChapterRequestDTO("Estratégias Avançadas", "Descrição", 2);
        ChapterResponseDTO created = new ChapterResponseDTO(2L, "Estratégias Avançadas", "Descrição", 2, 0L);

        Mockito.when(chapterService.createChapter(any(ChapterRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(created);

        mockMvc.perform(post("/admin/capitulos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Capítulo criado com sucesso"))
                .andExpect(jsonPath("$.data.title").value("Estratégias Avançadas"));
    }

    @Test
    void createChapter_ShouldReturn400_WhenValidationFails() throws Exception {
        ChapterRequestDTO dto = new ChapterRequestDTO("Ab", "Descrição", 0);

        mockMvc.perform(post("/admin/capitulos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createChapter_ShouldReturn409_WhenTitleConflicts() throws Exception {
        ChapterRequestDTO dto = new ChapterRequestDTO("Introdução ao Xadrez", "Descrição", null);

        Mockito.when(chapterService.createChapter(any(ChapterRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ConflictException("Já existe um capítulo com este título", List.of("Título já cadastrado")));

        mockMvc.perform(post("/admin/capitulos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateChapter_ShouldReturn200() throws Exception {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("Título Atualizado", "Nova desc", 2);
        ChapterResponseDTO updated = new ChapterResponseDTO(1L, "Título Atualizado", "Nova desc", 2, 2L);

        Mockito.when(chapterService.updateChapter(eq(1L), any(ChapterUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(updated);

        mockMvc.perform(put("/admin/capitulos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Capítulo atualizado com sucesso"))
                .andExpect(jsonPath("$.data.title").value("Título Atualizado"))
                .andExpect(jsonPath("$.data.displayOrder").value(2));
    }

    @Test
    void updateChapter_ShouldReturn400_WhenValidationFails() throws Exception {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("Ab", null, 0);

        mockMvc.perform(put("/admin/capitulos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateChapter_ShouldReturn404_WhenNotFound() throws Exception {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("Título Válido", null, null);

        Mockito.when(chapterService.updateChapter(eq(99L), any(ChapterUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ResourceNotFoundException("Capítulo não encontrado"));

        mockMvc.perform(put("/admin/capitulos/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateChapter_ShouldReturn422_WhenOrderIsInvalid() throws Exception {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO(null, null, 99);

        Mockito.when(chapterService.updateChapter(eq(1L), any(ChapterUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new BusinessRuleViolationException("Ordem inválida"));

        mockMvc.perform(put("/admin/capitulos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(422));
    }

    @Test
    void deleteChapter_ShouldReturn200() throws Exception {
        Mockito.doNothing().when(chapterService).deleteChapter(1L, mockedAdmin);

        mockMvc.perform(delete("/admin/capitulos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Capítulo excluído com sucesso"));
    }

    @Test
    void deleteChapter_ShouldReturn422_WhenHasLinkedSubtopics() throws Exception {
        Mockito.doThrow(new BusinessRuleViolationException("Não é possível excluir um capítulo que possui subtópicos vinculados"))
                .when(chapterService).deleteChapter(1L, mockedAdmin);

        mockMvc.perform(delete("/admin/capitulos/1"))
                .andExpect(status().is(422));
    }

    @Test
    void deleteChapter_ShouldReturn403_WhenUnauthorized() throws Exception {
        Mockito.doThrow(new UnauthorizedOperationException("Apenas administradores podem realizar esta operação"))
                .when(chapterService).deleteChapter(1L, mockedAdmin);

        mockMvc.perform(delete("/admin/capitulos/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reorderChapters_ShouldReturn200() throws Exception {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(2L, 1L));
        List<ChapterResponseDTO> reordered = List.of(
                new ChapterResponseDTO(2L, "Capítulo 2", null, 1, 1L),
                new ChapterResponseDTO(1L, "Capítulo 1", null, 2, 2L)
        );

        Mockito.when(chapterService.reorderChapters(any(ChapterReorderRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(reordered);

        mockMvc.perform(patch("/admin/capitulos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Capítulos reordenados com sucesso"))
                .andExpect(jsonPath("$.data[0].id").value(2))
                .andExpect(jsonPath("$.data[0].displayOrder").value(1));
    }

    @Test
    void reorderChapters_ShouldReturn400_WhenListIsEmpty() throws Exception {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of());

        mockMvc.perform(patch("/admin/capitulos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reorderChapters_ShouldReturn422_WhenBusinessRuleViolated() throws Exception {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(1L, 1L));

        Mockito.when(chapterService.reorderChapters(any(ChapterReorderRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new BusinessRuleViolationException("A lista contém IDs de capítulos duplicados"));

        mockMvc.perform(patch("/admin/capitulos/reordenar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(422));
    }
}
