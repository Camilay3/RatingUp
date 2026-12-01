package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.book.ChapterReorderRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterRequestDTO;
import com.quadcore.Ratingup.dto.book.ChapterResponseDTO;
import com.quadcore.Ratingup.dto.book.ChapterUpdateRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.FieldValidationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.model.book.Chapters;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.ChaptersRepository;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChapterServiceTest {

    @Mock
    private ChaptersRepository chaptersRepository;

    @Mock
    private SubtopicsRepository subtopicsRepository;

    @InjectMocks
    private ChapterService chapterService;

    private User admin;
    private User regularUser;
    private Chapters chapter1;
    private Chapters chapter2;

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
        chapter1.setDescription("Conceitos básicos");
        chapter1.setDisplayOrder(1);

        chapter2 = new Chapters();
        chapter2.setId(2L);
        chapter2.setTitle("O Tabuleiro e as Peças");
        chapter2.setDescription("Movimentos iniciais");
        chapter2.setDisplayOrder(2);
    }

    // --- LISTAR ---

    @Test
    void listChapters_ShouldReturnOrderedListWithSubtopicsCount() {
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(3L);
        when(subtopicsRepository.countByChapterId(2L)).thenReturn(5L);

        List<ChapterResponseDTO> result = chapterService.listChapters(admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).title()).isEqualTo("Introdução ao Xadrez");
        assertThat(result.get(0).subtopicsCount()).isEqualTo(3L);
        assertThat(result.get(1).displayOrder()).isEqualTo(2);
        assertThat(result.get(1).subtopicsCount()).isEqualTo(5L);
    }

    @Test
    void listChapters_ShouldThrowUnauthorized_WhenUserIsNotAdmin() {
        assertThatThrownBy(() -> chapterService.listChapters(regularUser))
                .isInstanceOf(UnauthorizedOperationException.class)
                .hasMessageContaining("Apenas administradores");
    }

    @Test
    void listChapters_ShouldThrowUnauthorized_WhenAdminIsBlocked() {
        admin.setBlocked(true);

        assertThatThrownBy(() -> chapterService.listChapters(admin))
                .isInstanceOf(UnauthorizedOperationException.class)
                .hasMessageContaining("Conta administrativa inativa ou bloqueada");
    }

    // --- BUSCAR POR ID ---

    @Test
    void getChapterById_ShouldReturnChapter_WhenFound() {
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(4L);

        ChapterResponseDTO result = chapterService.getChapterById(1L, admin);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("Introdução ao Xadrez");
        assertThat(result.subtopicsCount()).isEqualTo(4L);
    }

    @Test
    void getChapterById_ShouldThrowNotFound_WhenNotExists() {
        when(chaptersRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chapterService.getChapterById(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    // --- CRIAR ---

    @Test
    void createChapter_ShouldAppendAtEnd_WhenDisplayOrderIsNull() {
        ChapterRequestDTO dto = new ChapterRequestDTO("  Finais de Torre  ", "  Estudo de finais  ", null);

        when(chaptersRepository.existsByTitleIgnoreCase("Finais de Torre")).thenReturn(false);
        when(chaptersRepository.findTopByOrderByDisplayOrderDesc()).thenReturn(Optional.of(chapter2));
        when(chaptersRepository.save(any(Chapters.class))).thenAnswer(inv -> {
            Chapters c = inv.getArgument(0);
            c.setId(3L);
            return c;
        });

        ChapterResponseDTO result = chapterService.createChapter(dto, admin);

        assertThat(result.id()).isEqualTo(3L);
        assertThat(result.title()).isEqualTo("Finais de Torre");
        assertThat(result.description()).isEqualTo("Estudo de finais");
        assertThat(result.displayOrder()).isEqualTo(3);
        assertThat(result.subtopicsCount()).isZero();
        verify(chaptersRepository, never()).incrementDisplayOrderFrom(anyInt());
    }

    @Test
    void createChapter_ShouldShiftExistingChapters_WhenInsertedInMiddle() {
        ChapterRequestDTO dto = new ChapterRequestDTO("Capítulo Intermediário", "Descrição", 2);

        when(chaptersRepository.existsByTitleIgnoreCase("Capítulo Intermediário")).thenReturn(false);
        when(chaptersRepository.findTopByOrderByDisplayOrderDesc()).thenReturn(Optional.of(chapter2));
        when(chaptersRepository.save(any(Chapters.class))).thenAnswer(inv -> {
            Chapters c = inv.getArgument(0);
            c.setId(3L);
            return c;
        });

        ChapterResponseDTO result = chapterService.createChapter(dto, admin);

        assertThat(result.displayOrder()).isEqualTo(2);
        verify(chaptersRepository, times(1)).incrementDisplayOrderFrom(2);
        verify(chaptersRepository).save(any(Chapters.class));
    }

    @Test
    void createChapter_ShouldThrowConflict_WhenTitleAlreadyExists() {
        ChapterRequestDTO dto = new ChapterRequestDTO("Introdução ao Xadrez", "Desc", null);
        when(chaptersRepository.existsByTitleIgnoreCase("Introdução ao Xadrez")).thenReturn(true);

        assertThatThrownBy(() -> chapterService.createChapter(dto, admin))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Já existe um capítulo com este título");
        verify(chaptersRepository, never()).save(any());
    }

    @Test
    void createChapter_ShouldThrowFieldValidation_WhenTitleIsBlank() {
        ChapterRequestDTO dto = new ChapterRequestDTO("   ", "Desc", null);

        assertThatThrownBy(() -> chapterService.createChapter(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("título do capítulo é obrigatório");
    }

    @Test
    void createChapter_ShouldThrowBusinessRule_WhenOrderOutOfBounds() {
        ChapterRequestDTO dto = new ChapterRequestDTO("Novo Capítulo", "Desc", 5);
        when(chaptersRepository.existsByTitleIgnoreCase("Novo Capítulo")).thenReturn(false);
        when(chaptersRepository.findTopByOrderByDisplayOrderDesc()).thenReturn(Optional.of(chapter2));

        assertThatThrownBy(() -> chapterService.createChapter(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Ordem inválida");
    }

    @Test
    void createChapter_ShouldThrowUnauthorized_WhenCallerIsNotAdmin() {
        ChapterRequestDTO dto = new ChapterRequestDTO("Novo Capítulo", "Desc", null);

        assertThatThrownBy(() -> chapterService.createChapter(dto, regularUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }

    // --- ATUALIZAR ---

    @Test
    void updateChapter_ShouldUpdateTitleAndDescription_WithoutChangingOrder() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("Título Atualizado", "Nova descrição", null);

        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(chaptersRepository.existsByTitleIgnoreCaseAndIdNot("Título Atualizado", 1L)).thenReturn(false);
        when(chaptersRepository.save(any(Chapters.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(2L);

        ChapterResponseDTO result = chapterService.updateChapter(1L, dto, admin);

        assertThat(result.title()).isEqualTo("Título Atualizado");
        assertThat(result.description()).isEqualTo("Nova descrição");
        assertThat(result.displayOrder()).isEqualTo(1);
        assertThat(result.subtopicsCount()).isEqualTo(2L);
        verify(chaptersRepository).save(chapter1);
        verify(chaptersRepository, never()).saveAll(any());
    }

    @Test
    void updateChapter_ShouldRepositionAndRenumber_WhenDisplayOrderChanges() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO(null, null, 2);

        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(1L);

        ChapterResponseDTO result = chapterService.updateChapter(1L, dto, admin);

        assertThat(result.displayOrder()).isEqualTo(2);
        assertThat(chapter2.getDisplayOrder()).isEqualTo(1);
        assertThat(chapter1.getDisplayOrder()).isEqualTo(2);
        verify(chaptersRepository).saveAll(List.of(chapter2, chapter1));
    }

    @Test
    void updateChapter_ShouldThrowConflict_WhenTitleAlreadyUsedByAnotherChapter() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("O Tabuleiro e as Peças", null, null);
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(chaptersRepository.existsByTitleIgnoreCaseAndIdNot("O Tabuleiro e as Peças", 1L)).thenReturn(true);

        assertThatThrownBy(() -> chapterService.updateChapter(1L, dto, admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateChapter_ShouldThrowFieldValidation_WhenTitleIsBlank() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("   ", null, null);
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));

        assertThatThrownBy(() -> chapterService.updateChapter(1L, dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("não pode ser vazio");
    }

    @Test
    void updateChapter_ShouldThrowBusinessRule_WhenOrderInvalid() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO(null, null, 5);
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));

        assertThatThrownBy(() -> chapterService.updateChapter(1L, dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Ordem inválida");
    }

    @Test
    void updateChapter_ShouldThrowNotFound_WhenChapterNotFound() {
        ChapterUpdateRequestDTO dto = new ChapterUpdateRequestDTO("Título", null, null);
        when(chaptersRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chapterService.updateChapter(99L, dto, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- EXCLUIR ---

    @Test
    void deleteChapter_ShouldDeleteAndDecrementOrders_WhenNoSubtopicsLinked() {
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapterId(1L)).thenReturn(false);

        chapterService.deleteChapter(1L, admin);

        verify(chaptersRepository).delete(chapter1);
        verify(chaptersRepository).decrementDisplayOrderAfter(1);
    }

    @Test
    void deleteChapter_ShouldThrowBusinessRule_WhenHasLinkedSubtopics() {
        when(chaptersRepository.findById(1L)).thenReturn(Optional.of(chapter1));
        when(subtopicsRepository.existsByChapterId(1L)).thenReturn(true);

        assertThatThrownBy(() -> chapterService.deleteChapter(1L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("subtópicos vinculados");
        verify(chaptersRepository, never()).delete(any());
        verify(chaptersRepository, never()).decrementDisplayOrderAfter(anyInt());
    }

    @Test
    void deleteChapter_ShouldThrowNotFound_WhenNotFound() {
        when(chaptersRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chapterService.deleteChapter(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteChapter_ShouldThrowUnauthorized_WhenCallerIsNotAdmin() {
        assertThatThrownBy(() -> chapterService.deleteChapter(1L, regularUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }

    // --- REORDENAR ---

    @Test
    void reorderChapters_ShouldUpdateAllDisplayOrdersSuccessfully() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(2L, 1L));
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));
        when(subtopicsRepository.countByChapterId(2L)).thenReturn(1L);
        when(subtopicsRepository.countByChapterId(1L)).thenReturn(3L);

        List<ChapterResponseDTO> result = chapterService.reorderChapters(dto, admin);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo(2L);
        assertThat(result.get(0).displayOrder()).isEqualTo(1);
        assertThat(result.get(1).id()).isEqualTo(1L);
        assertThat(result.get(1).displayOrder()).isEqualTo(2);
        verify(chaptersRepository).saveAll(List.of(chapter2, chapter1));
    }

    @Test
    void reorderChapters_ShouldThrowFieldValidation_WhenListIsEmpty() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of());

        assertThatThrownBy(() -> chapterService.reorderChapters(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("lista de IDs");
    }

    @Test
    void reorderChapters_ShouldThrowFieldValidation_WhenListContainsNull() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(Arrays.asList(1L, null));

        assertThatThrownBy(() -> chapterService.reorderChapters(dto, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("não pode ser nulo");
    }

    @Test
    void reorderChapters_ShouldThrowBusinessRule_WhenListHasDuplicates() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(1L, 1L));

        assertThatThrownBy(() -> chapterService.reorderChapters(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("duplicados");
    }

    @Test
    void reorderChapters_ShouldThrowNotFound_WhenChapterIdDoesNotExist() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(1L, 99L));
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));

        assertThatThrownBy(() -> chapterService.reorderChapters(dto, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado: 99");
    }

    @Test
    void reorderChapters_ShouldThrowBusinessRule_WhenListDoesNotContainAllChapters() {
        ChapterReorderRequestDTO dto = new ChapterReorderRequestDTO(List.of(1L));
        when(chaptersRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(chapter1, chapter2));

        assertThatThrownBy(() -> chapterService.reorderChapters(dto, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("todos os capítulos cadastrados");
    }
}
