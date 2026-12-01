package com.quadcore.Ratingup.service;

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
import com.quadcore.Ratingup.model.board.MultipleChoiceOption;
import com.quadcore.Ratingup.model.board.MultipleChoiceQuestion;
import com.quadcore.Ratingup.model.book.Chapters;
import com.quadcore.Ratingup.model.book.Subtopics;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.MultipleChoiceOptionRepository;
import com.quadcore.Ratingup.repository.MultipleChoiceQuestionRepository;
import com.quadcore.Ratingup.repository.SubtopicPracticeSessionRepository;
import com.quadcore.Ratingup.repository.SubtopicsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminLessonContentServiceTest {

    private static final String PAWN_FEN = "7k/8/8/8/3P4/8/8/K7 w - - 0 1";
    private static final String START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Mock
    private SubtopicsRepository subtopicsRepository;

    @Mock
    private SubtopicPracticeSessionRepository subtopicPracticeSessionRepository;

    @Mock
    private MultipleChoiceQuestionRepository multipleChoiceQuestionRepository;

    @Mock
    private MultipleChoiceOptionRepository multipleChoiceOptionRepository;

    @InjectMocks
    private AdminLessonContentService adminLessonContentService;

    private User admin;
    private User regularUser;
    private Subtopics boardSubtopic;
    private Subtopics quizSubtopic;
    private MultipleChoiceQuestion question;
    private MultipleChoiceOption option1;
    private MultipleChoiceOption option2;
    private MultipleChoiceOption option3;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@test.com");
        admin.setRole(Roles.ADMIN);
        admin.setActive(true);
        admin.setBlocked(false);

        regularUser = new User();
        regularUser.setId(2L);
        regularUser.setEmail("user@test.com");
        regularUser.setRole(Roles.USER);
        regularUser.setActive(true);
        regularUser.setBlocked(false);

        Chapters chapter = new Chapters();
        chapter.setId(1L);
        chapter.setTitle("Movimento das peças");
        chapter.setDisplayOrder(3);

        boardSubtopic = Subtopics.builder()
                .id(10L)
                .title("Movimento do peão")
                .type(SubtopicType.BOARD)
                .displayOrder(1)
                .chapter(chapter)
                .content("<p>Conteúdo teórico</p>")
                .build();

        quizSubtopic = Subtopics.builder()
                .id(20L)
                .title("Objetivo do jogo")
                .type(SubtopicType.MULTIPLE_CHOICE)
                .displayOrder(2)
                .chapter(chapter)
                .content("<p>Objetivo</p>")
                .build();

        question = new MultipleChoiceQuestion();
        question.setId(100L);
        question.setSubtopic(quizSubtopic);
        question.setQuestionText("Qual o objetivo do xadrez?");

        option1 = new MultipleChoiceOption(1001L, question, "Xeque-mate no rei adversário", true);
        option2 = new MultipleChoiceOption(1002L, question, "Capturar todos os peões", false);
        option3 = new MultipleChoiceOption(1003L, question, "Empatar por afogamento", false);
    }

    // --- VISÃO GERAL E CONTEÚDO TEÓRICO ---

    @Test
    void getLessonContent_ShouldReturnOverviewWithBoardAndNullQuestion() {
        boardSubtopic.setInitialFen(PAWN_FEN);
        boardSubtopic.setSolutionMoves("d4d5");

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(10L)).thenReturn(Optional.empty());

        LessonContentOverviewDTO result = adminLessonContentService.getLessonContent(10L, admin);

        assertThat(result.subtopicId()).isEqualTo(10L);
        assertThat(result.board()).isNotNull();
        assertThat(result.board().initialFen()).isEqualTo(PAWN_FEN);
        assertThat(result.question()).isNull();
    }

    @Test
    void updateLessonTextContent_ShouldUpdateContentSuccessfully() {
        LessonTextContentRequestDTO dto = new LessonTextContentRequestDTO("  <h2>Novo conteúdo</h2>  ");
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));
        when(multipleChoiceQuestionRepository.findBySubtopicId(10L)).thenReturn(Optional.empty());

        LessonContentOverviewDTO result = adminLessonContentService.updateLessonTextContent(10L, dto, admin);

        assertThat(result.content()).isEqualTo("<h2>Novo conteúdo</h2>");
        verify(subtopicsRepository).save(boardSubtopic);
    }

    // --- TABULEIRO ---

    @Test
    void getBoardContent_ShouldReturnBoard_WhenConfigured() {
        boardSubtopic.setInitialFen(PAWN_FEN);
        boardSubtopic.setSolutionMoves("d4d5");
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        BoardContentResponseDTO result = adminLessonContentService.getBoardContent(10L, admin);

        assertThat(result.subtopicId()).isEqualTo(10L);
        assertThat(result.solutionMoves()).isEqualTo("d4d5");
    }

    @Test
    void getBoardContent_ShouldThrowNotFound_WhenNotConfigured() {
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.getBoardContent(10L, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Posição de tabuleiro não encontrada");
    }

    @Test
    void createBoardContent_ShouldCreateSingleMoveBoardSuccessfully() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(
                PAWN_FEN, "d4d5", null, "  Avance o peão  ");

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));

        BoardContentResponseDTO result = adminLessonContentService.createBoardContent(10L, dto, admin);

        assertThat(result.initialFen()).isEqualTo(PAWN_FEN);
        assertThat(result.solutionMoves()).isEqualTo("d4d5");
        assertThat(result.opponentMoves()).isNull();
        assertThat(result.practiceExplanation()).isEqualTo("Avance o peão");
    }

    @Test
    void createBoardContent_ShouldCreateMultiMoveWithOpponentSuccessfully() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(
                START_FEN, "e2e4, d2d4", "e7e5", "Abertura aberta");

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));

        BoardContentResponseDTO result = adminLessonContentService.createBoardContent(10L, dto, admin);

        assertThat(result.solutionMoves()).isEqualTo("e2e4,d2d4");
        assertThat(result.opponentMoves()).isEqualTo("e7e5");
    }

    @Test
    void createBoardContent_ShouldThrowBusinessRule_WhenSubtopicIsNotBoard() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "d4d5", null, null);
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(20L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("tipo BOARD");
    }

    @Test
    void createBoardContent_ShouldThrowConflict_WhenBoardAlreadyExists() {
        boardSubtopic.setInitialFen(PAWN_FEN);
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "d4d5", null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createBoardContent_ShouldThrowFieldValidation_WhenFenIsInvalid() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO("fen-invalido", "d4d5", null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("FEN inválido");
    }

    @Test
    void createBoardContent_ShouldThrowFieldValidation_WhenMoveFormatIsInvalid() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "z9z9", null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("Formato de movimento inválido");
    }

    @Test
    void createBoardContent_ShouldThrowBusinessRule_WhenMoveIsIllegalInPosition() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "d4d7", null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Movimento de solução ilegal");
    }

    @Test
    void createBoardContent_ShouldThrowBusinessRule_WhenTooManyOpponentMoves() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(START_FEN, "e2e4", "e7e5", null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("quantidade de movimentos do oponente");
    }

    @Test
    void createBoardContent_ShouldThrowUnauthorized_WhenUserIsNotAdmin() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "d4d5", null, null);

        assertThatThrownBy(() -> adminLessonContentService.createBoardContent(10L, dto, regularUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }

    @Test
    void updateBoardContent_ShouldUpdateAndClearSessions() {
        boardSubtopic.setInitialFen(PAWN_FEN);
        boardSubtopic.setSolutionMoves("d4d5");
        BoardContentRequestDTO dto = new BoardContentRequestDTO(START_FEN, "e2e4", null, "Nova explicação");

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));

        BoardContentResponseDTO result = adminLessonContentService.updateBoardContent(10L, dto, admin);

        assertThat(result.initialFen()).isEqualTo(START_FEN);
        assertThat(result.solutionMoves()).isEqualTo("e2e4");
        verify(subtopicPracticeSessionRepository).deleteBySubtopicId(10L);
    }

    @Test
    void updateBoardContent_ShouldThrowNotFound_WhenBoardNotConfigured() {
        BoardContentRequestDTO dto = new BoardContentRequestDTO(PAWN_FEN, "d4d5", null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.updateBoardContent(10L, dto, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteBoardContent_ShouldClearFieldsAndSessions() {
        boardSubtopic.setInitialFen(PAWN_FEN);
        boardSubtopic.setSolutionMoves("d4d5");
        boardSubtopic.setOpponentMoves("h8g8");
        boardSubtopic.setPracticeExplanation("Exp");

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        adminLessonContentService.deleteBoardContent(10L, admin);

        verify(subtopicPracticeSessionRepository).deleteBySubtopicId(10L);
        assertThat(boardSubtopic.getInitialFen()).isNull();
        assertThat(boardSubtopic.getSolutionMoves()).isNull();
        assertThat(boardSubtopic.getOpponentMoves()).isNull();
        assertThat(boardSubtopic.getPracticeExplanation()).isNull();
        verify(subtopicsRepository).save(boardSubtopic);
    }

    // --- QUESTÕES ---

    @Test
    void getQuestion_ShouldReturnQuestionWithOptions() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findByQuestionIdOrderByIdAsc(100L)).thenReturn(List.of(option1, option2));

        AdminQuestionResponseDTO result = adminLessonContentService.getQuestion(20L, admin);

        assertThat(result.id()).isEqualTo(100L);
        assertThat(result.options()).hasSize(2);
    }

    @Test
    void createQuestion_ShouldCreateWithoutOptions() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO("  Qual o objetivo?  ", null);
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());
        when(multipleChoiceQuestionRepository.save(any(MultipleChoiceQuestion.class))).thenAnswer(inv -> {
            MultipleChoiceQuestion q = inv.getArgument(0);
            q.setId(100L);
            return q;
        });

        AdminQuestionResponseDTO result = adminLessonContentService.createQuestion(20L, dto, admin);

        assertThat(result.id()).isEqualTo(100L);
        assertThat(result.questionText()).isEqualTo("Qual o objetivo?");
        assertThat(result.options()).isEmpty();
        verify(multipleChoiceOptionRepository, never()).saveAll(anyList());
    }

    @Test
    void createQuestion_ShouldCreateWithValidInitialOptions() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO(
                "Qual o objetivo?",
                List.of(
                        new AdminOptionRequestDTO("Xeque-mate", true),
                        new AdminOptionRequestDTO("Capturar peões", false)));

        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());
        when(multipleChoiceQuestionRepository.save(any(MultipleChoiceQuestion.class))).thenAnswer(inv -> {
            MultipleChoiceQuestion q = inv.getArgument(0);
            q.setId(100L);
            return q;
        });
        when(multipleChoiceOptionRepository.saveAll(anyList())).thenReturn(List.of(option1, option2));

        AdminQuestionResponseDTO result = adminLessonContentService.createQuestion(20L, dto, admin);

        assertThat(result.options()).hasSize(2);
        verify(multipleChoiceOptionRepository).saveAll(anyList());
    }

    @Test
    void createQuestion_ShouldThrowBusinessRule_WhenSubtopicIsNotMultipleChoice() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO("Pergunta?", null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(boardSubtopic));

        assertThatThrownBy(() -> adminLessonContentService.createQuestion(10L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("MULTIPLE_CHOICE");
    }

    @Test
    void createQuestion_ShouldThrowConflict_WhenQuestionAlreadyExists() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO("Pergunta?", null);
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.of(question));

        assertThatThrownBy(() -> adminLessonContentService.createQuestion(20L, dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createQuestion_ShouldThrowBusinessRule_WhenLessThanTwoOptions() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO(
                "Pergunta?",
                List.of(new AdminOptionRequestDTO("Única", true)));
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminLessonContentService.createQuestion(20L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("ao menos 2 opções");
    }

    @Test
    void createQuestion_ShouldThrowBusinessRule_WhenTwoCorrectOptions() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO(
                "Pergunta?",
                List.of(
                        new AdminOptionRequestDTO("Opção A", true),
                        new AdminOptionRequestDTO("Opção B", true)));
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminLessonContentService.createQuestion(20L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("exatamente uma opção correta");
    }

    @Test
    void createQuestion_ShouldThrowBusinessRule_WhenDuplicateOptionTexts() {
        AdminQuestionRequestDTO dto = new AdminQuestionRequestDTO(
                "Pergunta?",
                List.of(
                        new AdminOptionRequestDTO("Opção A", true),
                        new AdminOptionRequestDTO("opção a", false)));
        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(quizSubtopic));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminLessonContentService.createQuestion(20L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("duplicado");
    }

    @Test
    void updateQuestion_ShouldUpdateSuccessfully() {
        AdminQuestionUpdateRequestDTO dto = new AdminQuestionUpdateRequestDTO("Enunciado atualizado");
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceQuestionRepository.save(any(MultipleChoiceQuestion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(multipleChoiceOptionRepository.findByQuestionIdOrderByIdAsc(100L)).thenReturn(List.of(option1, option2));

        AdminQuestionResponseDTO result = adminLessonContentService.updateQuestion(20L, 100L, dto, admin);

        assertThat(result.questionText()).isEqualTo("Enunciado atualizado");
    }

    @Test
    void updateQuestion_ShouldThrowBusinessRule_WhenQuestionBelongsToAnotherSubtopic() {
        AdminQuestionUpdateRequestDTO dto = new AdminQuestionUpdateRequestDTO("Enunciado atualizado");
        when(subtopicsRepository.existsById(10L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));

        assertThatThrownBy(() -> adminLessonContentService.updateQuestion(10L, 100L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("não pertence a este subtópico");
    }

    @Test
    void deleteQuestion_ShouldCascadeDeleteOptionsAndQuestion() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));

        adminLessonContentService.deleteQuestion(20L, 100L, admin);

        verify(multipleChoiceOptionRepository).deleteByQuestionId(100L);
        verify(multipleChoiceQuestionRepository).deleteBySubtopicId(20L);
    }

    // --- OPÇÕES ---

    @Test
    void listOptions_ShouldReturnOrderedOptions() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findByQuestionIdOrderByIdAsc(100L)).thenReturn(List.of(option1, option2));

        List<AdminOptionResponseDTO> result = adminLessonContentService.listOptions(20L, 100L, admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).isCorrect()).isTrue();
    }

    @Test
    void createOption_ShouldCreateSuccessfully() {
        AdminOptionRequestDTO dto = new AdminOptionRequestDTO("Nova alternativa", false);
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCase(100L, "Nova alternativa"))
                .thenReturn(false);
        when(multipleChoiceOptionRepository.save(any(MultipleChoiceOption.class))).thenAnswer(inv -> {
            MultipleChoiceOption o = inv.getArgument(0);
            o.setId(1004L);
            return o;
        });

        AdminOptionResponseDTO result = adminLessonContentService.createOption(20L, 100L, dto, admin);

        assertThat(result.id()).isEqualTo(1004L);
        assertThat(result.optionText()).isEqualTo("Nova alternativa");
        assertThat(result.isCorrect()).isFalse();
    }

    @Test
    void createOption_ShouldThrowConflict_WhenDuplicateText() {
        AdminOptionRequestDTO dto = new AdminOptionRequestDTO("Xeque-mate no rei adversário", false);
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCase(
                100L, "Xeque-mate no rei adversário")).thenReturn(true);

        assertThatThrownBy(() -> adminLessonContentService.createOption(20L, 100L, dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createOption_ShouldThrowBusinessRule_WhenAnotherCorrectOptionAlreadyExists() {
        AdminOptionRequestDTO dto = new AdminOptionRequestDTO("Outra correta", true);
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCase(100L, "Outra correta"))
                .thenReturn(false);
        when(multipleChoiceOptionRepository.existsByQuestionIdAndIsCorrectTrue(100L)).thenReturn(true);

        assertThatThrownBy(() -> adminLessonContentService.createOption(20L, 100L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("já possui uma opção marcada como correta");
    }

    @Test
    void updateOption_ShouldUpdateTextAndCorrectFlag() {
        AdminOptionUpdateRequestDTO dto = new AdminOptionUpdateRequestDTO("Texto editado", false);
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findById(1001L)).thenReturn(Optional.of(option1));
        when(multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCaseAndIdNot(
                100L, "Texto editado", 1001L)).thenReturn(false);
        when(multipleChoiceOptionRepository.save(any(MultipleChoiceOption.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminOptionResponseDTO result = adminLessonContentService.updateOption(20L, 100L, 1001L, dto, admin);

        assertThat(result.optionText()).isEqualTo("Texto editado");
        assertThat(result.isCorrect()).isFalse();
    }

    @Test
    void updateOption_ShouldThrowBusinessRule_WhenMarkingTrueWhileAnotherIsCorrect() {
        AdminOptionUpdateRequestDTO dto = new AdminOptionUpdateRequestDTO(null, true);
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findById(1002L)).thenReturn(Optional.of(option2));
        when(multipleChoiceOptionRepository.existsByQuestionIdAndIsCorrectTrueAndIdNot(100L, 1002L))
                .thenReturn(true);

        assertThatThrownBy(() -> adminLessonContentService.updateOption(20L, 100L, 1002L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("outra opção marcada como correta");
    }

    @Test
    void deleteOption_ShouldDelete_WhenMoreThanTwoOptionsAndNotCorrect() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findById(1003L)).thenReturn(Optional.of(option3));
        when(multipleChoiceOptionRepository.countByQuestionId(100L)).thenReturn(3L);

        adminLessonContentService.deleteOption(20L, 100L, 1003L, admin);

        verify(multipleChoiceOptionRepository).delete(option3);
    }

    @Test
    void deleteOption_ShouldThrowBusinessRule_WhenAtMinimumTwoOptions() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findById(1002L)).thenReturn(Optional.of(option2));
        when(multipleChoiceOptionRepository.countByQuestionId(100L)).thenReturn(2L);

        assertThatThrownBy(() -> adminLessonContentService.deleteOption(20L, 100L, 1002L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("ao menos 2 opções");
        verify(multipleChoiceOptionRepository, never()).delete(any());
    }

    @Test
    void deleteOption_ShouldThrowBusinessRule_WhenOptionIsCorrect() {
        when(subtopicsRepository.existsById(20L)).thenReturn(true);
        when(multipleChoiceQuestionRepository.findById(100L)).thenReturn(Optional.of(question));
        when(multipleChoiceOptionRepository.findById(1001L)).thenReturn(Optional.of(option1));
        when(multipleChoiceOptionRepository.countByQuestionId(100L)).thenReturn(3L);

        assertThatThrownBy(() -> adminLessonContentService.deleteOption(20L, 100L, 1001L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("opção correta");
        verify(multipleChoiceOptionRepository, never()).delete(any());
    }
}
