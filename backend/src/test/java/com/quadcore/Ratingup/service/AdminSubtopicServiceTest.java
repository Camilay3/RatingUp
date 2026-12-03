package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.book.AdminSubtopicRequestDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicResponseDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicUpdateRequestDTO;
import com.quadcore.Ratingup.dto.book.SubtopicReorderRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.enums.SubtopicType;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.FieldValidationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.model.board.MultipleChoiceQuestion;
import com.quadcore.Ratingup.model.book.Chapters;
import com.quadcore.Ratingup.model.book.Subtopics;
import com.quadcore.Ratingup.model.profile.Progress;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.ChaptersRepository;
import com.quadcore.Ratingup.repository.MultipleChoiceOptionRepository;
import com.quadcore.Ratingup.repository.MultipleChoiceQuestionRepository;
import com.quadcore.Ratingup.repository.ProgressRepository;
import com.quadcore.Ratingup.repository.SubtopicPracticeSessionRepository;
import com.quadcore.Ratingup.repository.SubtopicsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminSubtopicServiceTest {

    @Mock
    private SubtopicsRepository subtopicsRepository;

    @Mock
    private ChaptersRepository chaptersRepository;

    @Mock
    private SubtopicPracticeSessionRepository subtopicPracticeSessionRepository;

    @Mock
    private MultipleChoiceQuestionRepository multipleChoiceQuestionRepository;

    @Mock
    private MultipleChoiceOptionRepository multipleChoiceOptionRepository;

    @Mock
    private ProgressRepository progressRepository;

    @InjectMocks
    private AdminSubtopicService adminSubtopicService;

    private User admin;
    private User regularUser;
    private Chapters chapter1;
    private Chapters chapter2;
    private Subtopics subtopic1;
    private Subtopics subtopic2;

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

        chapter1 = new Chapters();
        chapter1.setId(1L);
        chapter1.setTitle("Introdução ao Xadrez");
        chapter1.setDisplayOrder(1);

        chapter2 = new Chapters();
        chapter2.setId(2L);
        chapter2.setTitle("O Tabuleiro e as Peças");
        chapter2.setDisplayOrder(2);

        subtopic1 = Subtopics.builder()
                .id(10L)
                .title("História do Xadrez")
                .type(SubtopicType.MULTIPLE_CHOICE)
                .displayOrder(1)
                .chapter(chapter1)
                .build();

        subtopic2 = Subtopics.builder()
                .id(20L)
                .title("Objetivo do Jogo")
                .type(SubtopicType.BOARD)
                .displayOrder(2)
                .chapter(chapter1)
                .build();
    }

    // --- LISTAR ---

    @Test
    void listSubtopics_ShouldReturnAllOrdered_WhenChapterIdIsNull() {
        when(subtopicsRepository.findAllByOrderByChapter_DisplayOrderAscDisplayOrderAsc())
                .thenReturn(List.of(subtopic1, subtopic2));

        List<AdminSubtopicResponseDTO> result = adminSubtopicService.listSubtopics(null, admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).title()).isEqualTo("História do Xadrez");
        assertThat(result.get(1).title()).isEqualTo("Objetivo do Jogo");
    }

    @Test
    void listSubtopics_ShouldFilterByChapter_WhenChapterIdProvided() {
        when(chaptersRepository.existsById(1L)).thenReturn(true);
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        List<AdminSubtopicResponseDTO> result = adminSubtopicService.listSubtopics(1L, admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).chapterId()).isEqualTo(1L);
    }

    @Test
    void listSubtopics_ShouldThrowNotFound_WhenChapterFilterDoesNotExist() {
        when(chaptersRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> adminSubtopicService.listSubtopics(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    @Test
    void listSubtopics_ShouldThrowUnauthorized_WhenUserIsNotAdmin() {
        assertThatThrownBy(() -> adminSubtopicService.listSubtopics(null, regularUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }

    // --- BUSCAR POR ID ---

    @Test
    void getSubtopicById_ShouldReturnSubtopic_WhenFound() {
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));

        AdminSubtopicResponseDTO result = adminSubtopicService.getSubtopicById(10L, admin);

        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.title()).isEqualTo("História do Xadrez");
        assertThat(result.type()).isEqualTo(SubtopicType.MULTIPLE_CHOICE);
    }

    @Test
    void getSubtopicById_ShouldThrowNotFound_WhenNotExists() {
        when(subtopicsRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminSubtopicService.getSubtopicById(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Subtópico não encontrado");
    }

    // --- CRIAR ---

    @Test
    void createSubtopic_ShouldAppendAtEnd_WhenDisplayOrderIsNull() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(
                1L, "  Xeque e Xeque-Mate  ", SubtopicType.BOARD, null);

        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCase(1L, "Xeque e Xeque-Mate")).thenReturn(false);
        when(subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(1L)).thenReturn(Optional.of(subtopic2));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> {
            Subtopics s = inv.getArgument(0);
            s.setId(30L);
            return s;
        });

        AdminSubtopicResponseDTO result = adminSubtopicService.createSubtopic(dto, admin);

        assertThat(result.id()).isEqualTo(30L);
        assertThat(result.title()).isEqualTo("Xeque e Xeque-Mate");
        assertThat(result.displayOrder()).isEqualTo(3);
        verify(subtopicsRepository, never()).incrementDisplayOrderFrom(anyLong(), anyInt());
    }

    @Test
    void createSubtopic_ShouldShiftExisting_WhenInsertedInMiddle() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(
                1L, "Novo Subtópico", SubtopicType.BOARD, 2);

        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCase(1L, "Novo Subtópico")).thenReturn(false);
        when(subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(1L)).thenReturn(Optional.of(subtopic2));
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> {
            Subtopics s = inv.getArgument(0);
            s.setId(30L);
            return s;
        });

        AdminSubtopicResponseDTO result = adminSubtopicService.createSubtopic(dto, admin);

        assertThat(result.displayOrder()).isEqualTo(2);
        verify(subtopicsRepository).incrementDisplayOrderFrom(1L, 2);
    }

    @Test
    void createSubtopic_ShouldThrowNotFound_WhenChapterDoesNotExist() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(99L, "Subtópico", SubtopicType.BOARD, null);
        when(chaptersRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminSubtopicService.createSubtopic(dto, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createSubtopic_ShouldThrowConflict_WhenTitleDuplicateInChapter() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(1L, "História do Xadrez", SubtopicType.BOARD, null);
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCase(1L, "História do Xadrez")).thenReturn(true);

        assertThatThrownBy(() -> adminSubtopicService.createSubtopic(dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createSubtopic_ShouldThrowFieldValidation_WhenTitleIsBlank() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(1L, "   ", SubtopicType.BOARD, null);

        assertThatThrownBy(() -> adminSubtopicService.createSubtopic(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("título do subtópico é obrigatório");
    }

    @Test
    void createSubtopic_ShouldThrowBusinessRule_WhenOrderInvalid() {
        AdminSubtopicRequestDTO dto = new AdminSubtopicRequestDTO(1L, "Subtópico", SubtopicType.BOARD, 5);
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCase(1L, "Subtópico")).thenReturn(false);
        when(subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(1L)).thenReturn(Optional.of(subtopic2));

        assertThatThrownBy(() -> adminSubtopicService.createSubtopic(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Ordem inválida");
    }

    // --- ATUALIZAR ---

    @Test
    void updateSubtopic_ShouldUpdateTitleAndType_InSameChapter() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(
                "Novo Título", SubtopicType.BOARD, null, null);

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(1L, "Novo Título", 10L))
                .thenReturn(false);
        when(subtopicsRepository.save(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminSubtopicResponseDTO result = adminSubtopicService.updateSubtopic(10L, dto, admin);

        assertThat(result.title()).isEqualTo("Novo Título");
        assertThat(result.type()).isEqualTo(SubtopicType.BOARD);
        assertThat(result.displayOrder()).isEqualTo(1);
        verify(subtopicsRepository).save(subtopic1);
        verify(subtopicsRepository, never()).saveAll(any());
    }

    @Test
    void updateSubtopic_ShouldRepositionAndRenumber_WhenOrderChangesInSameChapter() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(null, null, 2, null);

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        AdminSubtopicResponseDTO result = adminSubtopicService.updateSubtopic(10L, dto, admin);

        assertThat(result.displayOrder()).isEqualTo(2);
        assertThat(subtopic2.getDisplayOrder()).isEqualTo(1);
        assertThat(subtopic1.getDisplayOrder()).isEqualTo(2);
        verify(subtopicsRepository).saveAll(List.of(subtopic2, subtopic1));
    }

    @Test
    void updateSubtopic_ShouldMoveToAnotherChapter_AndAdjustOldChapterAndProgress() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(null, null, 1, 2L);

        Subtopics subChapter2 = Subtopics.builder()
                .id(30L)
                .title("Casas e Colunas")
                .type(SubtopicType.BOARD)
                .displayOrder(1)
                .chapter(chapter2)
                .build();

        Progress userProgress = new Progress();
        userProgress.setChapters(1);
        userProgress.setSubtopics(2);

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(2L, "História do Xadrez", 10L))
                .thenReturn(false);
        when(chaptersRepository.findById(2L)).thenReturn(Optional.of(chapter2));
        when(subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(2L)).thenReturn(Optional.of(subChapter2));
        when(subtopicsRepository.saveAndFlush(any(Subtopics.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(1L);
        when(progressRepository.findByChapters(1)).thenReturn(List.of(userProgress));

        AdminSubtopicResponseDTO result = adminSubtopicService.updateSubtopic(10L, dto, admin);

        assertThat(result.chapterId()).isEqualTo(2L);
        assertThat(result.displayOrder()).isEqualTo(1);
        verify(subtopicsRepository).incrementDisplayOrderFrom(2L, 1);
        verify(subtopicsRepository).saveAndFlush(subtopic1);
        verify(subtopicsRepository).decrementDisplayOrderAfter(1L, 1);
        assertThat(userProgress.getSubtopics()).isEqualTo(1);
        verify(progressRepository).saveAll(List.of(userProgress));
    }

    @Test
    void updateSubtopic_ShouldThrowConflict_WhenTitleDuplicate() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO("Objetivo do Jogo", null, null, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(1L, "Objetivo do Jogo", 10L))
                .thenReturn(true);

        assertThatThrownBy(() -> adminSubtopicService.updateSubtopic(10L, dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateSubtopic_ShouldThrowNotFound_WhenTargetChapterDoesNotExist() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(null, null, null, 99L);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(99L, "História do Xadrez", 10L))
                .thenReturn(false);
        when(chaptersRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminSubtopicService.updateSubtopic(10L, dto, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    @Test
    void updateSubtopic_ShouldThrowBusinessRule_WhenOrderInvalid() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO(null, null, 5, null);
        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        assertThatThrownBy(() -> adminSubtopicService.updateSubtopic(10L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Ordem inválida");
    }

    @Test
    void updateSubtopic_ShouldThrowNotFound_WhenSubtopicNotFound() {
        AdminSubtopicUpdateRequestDTO dto = new AdminSubtopicUpdateRequestDTO("Título", null, null, null);
        when(subtopicsRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminSubtopicService.updateSubtopic(99L, dto, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- EXCLUIR COM CASCATA ---

    @Test
    void deleteSubtopic_ShouldCascadeDeleteContentAndAdjustOrdersAndProgress() {
        MultipleChoiceQuestion question = new MultipleChoiceQuestion();
        question.setId(50L);
        question.setSubtopic(subtopic1);

        Progress beforeRemoved = new Progress();
        beforeRemoved.setChapters(1);
        beforeRemoved.setSubtopics(1);

        Progress afterRemoved = new Progress();
        afterRemoved.setChapters(1);
        afterRemoved.setSubtopics(3);

        when(subtopicsRepository.findById(10L)).thenReturn(Optional.of(subtopic1));
        when(multipleChoiceQuestionRepository.findBySubtopicId(10L)).thenReturn(Optional.of(question));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(2L);
        when(progressRepository.findByChapters(1)).thenReturn(List.of(beforeRemoved, afterRemoved));

        adminSubtopicService.deleteSubtopic(10L, admin);

        verify(subtopicPracticeSessionRepository).deleteBySubtopicId(10L);
        verify(multipleChoiceOptionRepository).deleteByQuestionId(50L);
        verify(multipleChoiceQuestionRepository).deleteBySubtopicId(10L);
        verify(subtopicsRepository).delete(subtopic1);
        verify(subtopicsRepository).flush();
        verify(subtopicsRepository).decrementDisplayOrderAfter(1L, 1);

        assertThat(beforeRemoved.getSubtopics()).isEqualTo(1);
        assertThat(afterRemoved.getSubtopics()).isEqualTo(2);
        verify(progressRepository).saveAll(List.of(beforeRemoved, afterRemoved));
    }

    @Test
    void deleteSubtopic_ShouldClampProgressToOne_WhenLastSubtopicOfChapterIsRemoved() {
        Progress userProgress = new Progress();
        userProgress.setChapters(1);
        userProgress.setSubtopics(2);

        when(subtopicsRepository.findById(20L)).thenReturn(Optional.of(subtopic2));
        when(multipleChoiceQuestionRepository.findBySubtopicId(20L)).thenReturn(Optional.empty());
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(0L);
        when(progressRepository.findByChapters(1)).thenReturn(List.of(userProgress));

        adminSubtopicService.deleteSubtopic(20L, admin);

        verify(subtopicPracticeSessionRepository).deleteBySubtopicId(20L);
        verify(multipleChoiceOptionRepository, never()).deleteByQuestionId(anyLong());
        verify(multipleChoiceQuestionRepository, never()).deleteBySubtopicId(anyLong());
        assertThat(userProgress.getSubtopics()).isEqualTo(1);
        verify(progressRepository).saveAll(List.of(userProgress));
    }

    @Test
    void deleteSubtopic_ShouldThrowNotFound_WhenNotFound() {
        when(subtopicsRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminSubtopicService.deleteSubtopic(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteSubtopic_ShouldThrowUnauthorized_WhenCallerIsNotAdmin() {
        assertThatThrownBy(() -> adminSubtopicService.deleteSubtopic(10L, regularUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }

    // --- REORDENAR ---

    @Test
    void reorderSubtopics_ShouldUpdateDisplayOrdersSuccessfully() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(20L, 10L));
        when(chaptersRepository.existsById(1L)).thenReturn(true);
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        List<AdminSubtopicResponseDTO> result = adminSubtopicService.reorderSubtopics(dto, admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo(20L);
        assertThat(result.get(0).displayOrder()).isEqualTo(1);
        assertThat(result.get(1).id()).isEqualTo(10L);
        assertThat(result.get(1).displayOrder()).isEqualTo(2);
        verify(subtopicsRepository).saveAll(List.of(subtopic2, subtopic1));
    }

    @Test
    void reorderSubtopics_ShouldThrowNotFound_WhenChapterDoesNotExist() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(99L, List.of(10L));
        when(chaptersRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    @Test
    void reorderSubtopics_ShouldThrowFieldValidation_WhenListIsEmpty() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of());

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("lista de IDs");
    }

    @Test
    void reorderSubtopics_ShouldThrowFieldValidation_WhenListContainsNull() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, Arrays.asList(10L, null));

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("não pode ser nulo");
    }

    @Test
    void reorderSubtopics_ShouldThrowBusinessRule_WhenDuplicatesExist() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(10L, 10L));
        when(chaptersRepository.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("duplicados");
    }

    @Test
    void reorderSubtopics_ShouldThrowNotFound_WhenSubtopicNotInChapter() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(10L, 999L));
        when(chaptersRepository.existsById(1L)).thenReturn(true);
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Subtópico não encontrado no capítulo informado: 999");
    }

    @Test
    void reorderSubtopics_ShouldThrowBusinessRule_WhenListIsIncomplete() {
        SubtopicReorderRequestDTO dto = new SubtopicReorderRequestDTO(1L, List.of(10L));
        when(chaptersRepository.existsById(1L)).thenReturn(true);
        when(subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(subtopic1, subtopic2));

        assertThatThrownBy(() -> adminSubtopicService.reorderSubtopics(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("todos os subtópicos do capítulo");
    }
}
