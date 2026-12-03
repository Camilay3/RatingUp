package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.board.QuizAnswerRequestDTO;
import com.quadcore.Ratingup.dto.board.QuizAnswerResultDTO;
import com.quadcore.Ratingup.dto.board.QuizResponseDTO;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.MultipleChoiceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class MultipleChoiceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private MultipleChoiceService multipleChoiceService;

    @InjectMocks
    private MultipleChoiceController multipleChoiceController;

    private ObjectMapper objectMapper;
    private User mockedUser;

    @BeforeEach
    void setUp() {
        mockedUser = null;
        mockMvc = MockMvcBuilders.standaloneSetup(multipleChoiceController)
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
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("Should get quiz successfully")
    void testGetQuiz() throws Exception {
        QuizResponseDTO responseDTO = new QuizResponseDTO(1L, "Question?", List.of());

        when(multipleChoiceService.getQuiz(1L)).thenReturn(responseDTO);

        mockMvc.perform(get("/multiple-choice/session/quiz/1")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionText").value("Question?"));
    }

    @Test
    @DisplayName("Should answer quiz successfully")
    void testAnswerQuiz() throws Exception {
        QuizAnswerRequestDTO dto = new QuizAnswerRequestDTO(1L, 1L);
        QuizAnswerResultDTO responseDTO = new QuizAnswerResultDTO(true);

        when(multipleChoiceService.answerQuiz(any(QuizAnswerRequestDTO.class))).thenReturn(responseDTO);

        mockMvc.perform(post("/multiple-choice/session/quiz/answer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(true));
    }

    @Test
    @DisplayName("Should pass authenticated user ID when answering quiz")
    void testAnswerQuizAuthenticated() throws Exception {
        mockedUser = new User();
        mockedUser.setId(9L);

        QuizAnswerRequestDTO dto = new QuizAnswerRequestDTO(1L, 1L);
        when(multipleChoiceService.answerQuiz(any(QuizAnswerRequestDTO.class), eq(9L)))
                .thenReturn(new QuizAnswerResultDTO(true));

        mockMvc.perform(post("/multiple-choice/session/quiz/answer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(true));
    }
}
