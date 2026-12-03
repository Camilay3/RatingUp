package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.board.AdminOptionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentResponseDTO;
import com.quadcore.Ratingup.dto.board.LessonContentOverviewDTO;
import com.quadcore.Ratingup.dto.board.LessonTextContentRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.enums.SubtopicType;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.FieldValidationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminLessonContentService;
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
class AdminLessonContentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AdminLessonContentService adminLessonContentService;

    @InjectMocks
    private AdminLessonContentController adminLessonContentController;

    private ObjectMapper objectMapper;
    private User mockedAdmin;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        mockedAdmin = new User();
        mockedAdmin.setId(1L);
        mockedAdmin.setEmail("admin@test.com");
        mockedAdmin.setRole(Roles.ADMIN);
        mockedAdmin.setActive(true);
        mockedAdmin.setBlocked(false);

        mockMvc = MockMvcBuilders.standaloneSetup(adminLessonContentController)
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

    // --- VISÃO GERAL E CONTEÚDO ---

    @Test
    void getLessonContent_ShouldReturn200() throws Exception {
        BoardContentResponseDTO board = new BoardContentResponseDTO(
                10L, "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Avance o peão");
        LessonContentOverviewDTO overview = new LessonContentOverviewDTO(
                10L, "Movimento do peão", SubtopicType.BOARD, "<p>Texto</p>", board, null);

        Mockito.when(adminLessonContentService.getLessonContent(10L, mockedAdmin)).thenReturn(overview);

        mockMvc.perform(get("/admin/licoes/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.subtopicId").value(10))
                .andExpect(jsonPath("$.data.board.solutionMoves").value("d4d5"));
    }

    @Test
    void updateLessonTextContent_ShouldReturn200() throws Exception {
        LessonTextContentRequestDTO dto = new LessonTextContentRequestDTO("<p>Atualizado</p>");
        LessonContentOverviewDTO overview = new LessonContentOverviewDTO(
                10L, "Movimento do peão", SubtopicType.BOARD, "<p>Atualizado</p>", null, null);

        Mockito.when(adminLessonContentService.updateLessonTextContent(
                eq(10L), any(LessonTextContentRequestDTO.class), eq(mockedAdmin))).thenReturn(overview);

        mockMvc.perform(put("/admin/licoes/10/conteudo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.content").value("<p>Atualizado</p>"));
    }

    // --- TABULEIROS ---

    @Test
    void getBoardContent_ShouldReturn200() throws Exception {
        BoardContentResponseDTO board = new BoardContentResponseDTO(
                10L, "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Avance");
        Mockito.when(adminLessonContentService.getBoardContent(10L, mockedAdmin)).thenReturn(board);

        mockMvc.perform(get("/admin/licoes/10/tabuleiros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.solutionMoves").value("d4d5"));
    }

    @Test
    void createBoardContent_ShouldReturn201() throws Exception {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(
                "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Explicação");
        BoardContentResponseDTO created = new BoardContentResponseDTO(
                10L, "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Explicação");

        Mockito.when(adminLessonContentService.createBoardContent(
                eq(10L), any(BoardContentRequestDTO.class), eq(mockedAdmin))).thenReturn(created);

        mockMvc.perform(post("/admin/licoes/10/tabuleiros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Posição de tabuleiro cadastrada com sucesso"));
    }

    @Test
    void createBoardContent_ShouldReturn400_WhenValidationFails() throws Exception {
        BoardContentRequestDTO dto = new BoardContentRequestDTO("", "", null, null);

        mockMvc.perform(post("/admin/licoes/10/tabuleiros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createBoardContent_ShouldReturn422_WhenFenIsInvalid() throws Exception {
        BoardContentRequestDTO dto = new BoardContentRequestDTO("fen-invalido", "d4d5", null, null);

        Mockito.when(adminLessonContentService.createBoardContent(
                eq(10L), any(BoardContentRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new FieldValidationException("initialFen", "FEN inválido para o tabuleiro de xadrez"));

        mockMvc.perform(post("/admin/licoes/10/tabuleiros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(422));
    }

    @Test
    void updateBoardContent_ShouldReturn200() throws Exception {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(
                "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Atualizado");
        BoardContentResponseDTO updated = new BoardContentResponseDTO(
                10L, "7k/8/8/8/3P4/8/8/K7 w - - 0 1", "d4d5", null, "Atualizado");

        Mockito.when(adminLessonContentService.updateBoardContent(
                eq(10L), any(BoardContentRequestDTO.class), eq(mockedAdmin))).thenReturn(updated);

        mockMvc.perform(put("/admin/licoes/10/tabuleiros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Posição de tabuleiro atualizada com sucesso"));
    }

    @Test
    void deleteBoardContent_ShouldReturn200() throws Exception {
        Mockito.doNothing().when(adminLessonContentService).deleteBoardContent(10L, mockedAdmin);

        mockMvc.perform(delete("/admin/licoes/10/tabuleiros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Posição de tabuleiro removida com sucesso"));
    }

    // --- QUESTÕES ---

    @Test
    void getQuestion_ShouldReturn200() throws Exception {
        AdminQuestionResponseDTO question = new AdminQuestionResponseDTO(
                100L, 20L, "Qual o objetivo?",
                List.of(new AdminOptionResponseDTO(1001L, 100L, "Xeque-mate", true)));

        Mockito.when(adminLessonContentService.getQuestion(20L, mockedAdmin)).thenReturn(question);

        mockMvc.perform(get("/admin/licoes/20/questoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.options[0].isCorrect").value(true));
    }

    @Test
    void createQuestion_ShouldReturn201() throws Exception {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO(
                "Qual o objetivo?",
                List.of(
                        new AdminOptionRequestDTO("Xeque-mate", true),
                        new AdminOptionRequestDTO("Empate", false)));
        AdminQuestionResponseDTO created = new AdminQuestionResponseDTO(
                100L, 20L, "Qual o objetivo?",
                List.of(
                        new AdminOptionResponseDTO(1001L, 100L, "Xeque-mate", true),
                        new AdminOptionResponseDTO(1002L, 100L, "Empate", false)));

        Mockito.when(adminLessonContentService.createQuestion(
                eq(20L), any(AdminQuestionRequestDTO.class), eq(mockedAdmin))).thenReturn(created);

        mockMvc.perform(post("/admin/licoes/20/questoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Questão criada com sucesso"))
                .andExpect(jsonPath("$.data.options").isArray());
    }

    @Test
    void createQuestion_ShouldReturn409_WhenAlreadyExists() throws Exception {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO("Qual o objetivo?", null);

        Mockito.when(adminLessonContentService.createQuestion(
                eq(20L), any(AdminQuestionRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ConflictException("Este subtópico já possui uma questão cadastrada"));

        mockMvc.perform(post("/admin/licoes/20/questoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateQuestion_ShouldReturn200() throws Exception {
        AdminQuestionUpdateRequestDTO dto = new AdminQuestionUpdateRequestDTO("Novo enunciado");
        AdminQuestionResponseDTO updated = new AdminQuestionResponseDTO(100L, 20L, "Novo enunciado", List.of());

        Mockito.when(adminLessonContentService.updateQuestion(
                eq(20L), eq(100L), any(AdminQuestionUpdateRequestDTO.class), eq(mockedAdmin))).thenReturn(updated);

        mockMvc.perform(put("/admin/licoes/20/questoes/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.questionText").value("Novo enunciado"));
    }

    @Test
    void deleteQuestion_ShouldReturn200() throws Exception {
        Mockito.doNothing().when(adminLessonContentService).deleteQuestion(20L, 100L, mockedAdmin);

        mockMvc.perform(delete("/admin/licoes/20/questoes/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Questão excluída com sucesso"));
    }

    // --- OPÇÕES ---

    @Test
    void listOptions_ShouldReturn200() throws Exception {
        Mockito.when(adminLessonContentService.listOptions(20L, 100L, mockedAdmin))
                .thenReturn(List.of(new AdminOptionResponseDTO(1001L, 100L, "Xeque-mate", true)));

        mockMvc.perform(get("/admin/licoes/20/questoes/100/opcoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].optionText").value("Xeque-mate"));
    }

    @Test
    void createOption_ShouldReturn201() throws Exception {
        AdminOptionRequestDTO dto = new AdminOptionRequestDTO("Nova opção", false);
        AdminOptionResponseDTO created = new AdminOptionResponseDTO(1003L, 100L, "Nova opção", false);

        Mockito.when(adminLessonContentService.createOption(
                eq(20L), eq(100L), any(AdminOptionRequestDTO.class), eq(mockedAdmin))).thenReturn(created);

        mockMvc.perform(post("/admin/licoes/20/questoes/100/opcoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Opção criada com sucesso"))
                .andExpect(jsonPath("$.data.id").value(1003));
    }

    @Test
    void updateOption_ShouldReturn200() throws Exception {
        AdminOptionUpdateRequestDTO dto = new AdminOptionUpdateRequestDTO("Texto editado", false);
        AdminOptionResponseDTO updated = new AdminOptionResponseDTO(1002L, 100L, "Texto editado", false);

        Mockito.when(adminLessonContentService.updateOption(
                eq(20L), eq(100L), eq(1002L), any(AdminOptionUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(updated);

        mockMvc.perform(put("/admin/licoes/20/questoes/100/opcoes/1002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.optionText").value("Texto editado"));
    }

    @Test
    void deleteOption_ShouldReturn200() throws Exception {
        Mockito.doNothing().when(adminLessonContentService).deleteOption(20L, 100L, 1003L, mockedAdmin);

        mockMvc.perform(delete("/admin/licoes/20/questoes/100/opcoes/1003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Opção excluída com sucesso"));
    }

    @Test
    void deleteOption_ShouldReturn422_WhenIntegrityViolated() throws Exception {
        Mockito.doThrow(new BusinessRuleViolationException("A questão deve manter ao menos 2 opções de resposta"))
                .when(adminLessonContentService).deleteOption(20L, 100L, 1002L, mockedAdmin);

        mockMvc.perform(delete("/admin/licoes/20/questoes/100/opcoes/1002"))
                .andExpect(status().is(422));
    }

    @Test
    void getLessonContent_ShouldReturn403_WhenUnauthorized() throws Exception {
        Mockito.when(adminLessonContentService.getLessonContent(10L, mockedAdmin))
                .thenThrow(new UnauthorizedOperationException("Apenas administradores podem realizar esta operação"));

        mockMvc.perform(get("/admin/licoes/10"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getLessonContent_ShouldReturn404_WhenNotFound() throws Exception {
        Mockito.when(adminLessonContentService.getLessonContent(99L, mockedAdmin))
                .thenThrow(new ResourceNotFoundException("Subtópico não encontrado"));

        mockMvc.perform(get("/admin/licoes/99"))
                .andExpect(status().isNotFound());
    }
}
