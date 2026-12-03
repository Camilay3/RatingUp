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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ChapterService {

    private final ChaptersRepository chaptersRepository;
    private final SubtopicsRepository subtopicsRepository;

    public ChapterService(ChaptersRepository chaptersRepository, SubtopicsRepository subtopicsRepository) {
        this.chaptersRepository = chaptersRepository;
        this.subtopicsRepository = subtopicsRepository;
    }

    @Transactional(readOnly = true)
    public List<ChapterResponseDTO> listChapters(User adminLogado) {
        validateAdminPermission(adminLogado);

        return chaptersRepository.findAllByOrderByDisplayOrderAsc()
                .stream()
                .map(cap -> new ChapterResponseDTO(cap, subtopicsRepository.countByChapterId(cap.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ChapterResponseDTO getChapterById(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        Chapters chapter = findChapterOrThrow(id);
        return new ChapterResponseDTO(chapter, subtopicsRepository.countByChapterId(chapter.getId()));
    }

    @Transactional
    public ChapterResponseDTO createChapter(ChapterRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        String trimmedTitle = dto.title() == null ? "" : dto.title().trim();
        if (trimmedTitle.isEmpty()) {
            throw new FieldValidationException("title", "O título do capítulo é obrigatório");
        }

        if (chaptersRepository.existsByTitleIgnoreCase(trimmedTitle)) {
            throw new ConflictException("Já existe um capítulo com este título", List.of("Título já cadastrado"));
        }

        int maxOrder = chaptersRepository.findTopByOrderByDisplayOrderDesc()
                .map(Chapters::getDisplayOrder)
                .orElse(0);

        int targetOrder;
        if (dto.displayOrder() == null) {
            targetOrder = maxOrder + 1;
        } else {
            if (dto.displayOrder() < 1 || dto.displayOrder() > maxOrder + 1) {
                throw new BusinessRuleViolationException(
                        "Ordem inválida. Informe um valor entre 1 e " + (maxOrder + 1));
            }
            targetOrder = dto.displayOrder();
        }

        if (targetOrder <= maxOrder) {
            chaptersRepository.incrementDisplayOrderFrom(targetOrder);
        }

        Chapters chapter = new Chapters();
        chapter.setTitle(trimmedTitle);
        chapter.setDescription(dto.description() != null ? dto.description().trim() : null);
        chapter.setDisplayOrder(targetOrder);

        Chapters savedChapter = chaptersRepository.save(chapter);
        return new ChapterResponseDTO(savedChapter, 0L);
    }

    @Transactional
    public ChapterResponseDTO updateChapter(Long id, ChapterUpdateRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        Chapters chapter = findChapterOrThrow(id);

        if (dto.title() != null) {
            String trimmedTitle = dto.title().trim();
            if (trimmedTitle.isEmpty()) {
                throw new FieldValidationException("title", "O título do capítulo não pode ser vazio");
            }
            if (chaptersRepository.existsByTitleIgnoreCaseAndIdNot(trimmedTitle, id)) {
                throw new ConflictException("Já existe um capítulo com este título", List.of("Título já cadastrado"));
            }
            chapter.setTitle(trimmedTitle);
        }

        if (dto.description() != null) {
            chapter.setDescription(dto.description().trim());
        }

        if (dto.displayOrder() != null && !dto.displayOrder().equals(chapter.getDisplayOrder())) {
            List<Chapters> allChapters = new ArrayList<>(chaptersRepository.findAllByOrderByDisplayOrderAsc());
            if (dto.displayOrder() < 1 || dto.displayOrder() > allChapters.size()) {
                throw new BusinessRuleViolationException(
                        "Ordem inválida. Informe um valor entre 1 e " + allChapters.size());
            }

            allChapters.removeIf(c -> c.getId().equals(id));
            allChapters.add(dto.displayOrder() - 1, chapter);

            for (int i = 0; i < allChapters.size(); i++) {
                allChapters.get(i).setDisplayOrder(i + 1);
            }
            chaptersRepository.saveAll(allChapters);
        } else {
            chaptersRepository.save(chapter);
        }

        return new ChapterResponseDTO(chapter, subtopicsRepository.countByChapterId(id));
    }

    @Transactional
    public void deleteChapter(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        Chapters chapter = findChapterOrThrow(id);

        if (subtopicsRepository.existsByChapterId(id)) {
            throw new BusinessRuleViolationException(
                    "Não é possível excluir um capítulo que possui subtópicos vinculados");
        }

        Integer deletedOrder = chapter.getDisplayOrder();
        chaptersRepository.delete(chapter);
        chaptersRepository.decrementDisplayOrderAfter(deletedOrder);
    }

    @Transactional
    public List<ChapterResponseDTO> reorderChapters(ChapterReorderRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (dto == null || dto.chapterIds() == null || dto.chapterIds().isEmpty()) {
            throw new FieldValidationException("chapterIds", "A lista de IDs dos capítulos é obrigatória");
        }

        for (Long chapterId : dto.chapterIds()) {
            if (chapterId == null) {
                throw new FieldValidationException("chapterIds", "ID do capítulo não pode ser nulo");
            }
        }

        Set<Long> uniqueIds = new LinkedHashSet<>(dto.chapterIds());
        if (uniqueIds.size() != dto.chapterIds().size()) {
            throw new BusinessRuleViolationException("A lista contém IDs de capítulos duplicados");
        }

        List<Chapters> existingChapters = chaptersRepository.findAllByOrderByDisplayOrderAsc();
        Map<Long, Chapters> chapterMap = existingChapters.stream()
                .collect(Collectors.toMap(Chapters::getId, Function.identity()));

        List<Chapters> reordered = new ArrayList<>(dto.chapterIds().size());
        for (int i = 0; i < dto.chapterIds().size(); i++) {
            Long chapterId = dto.chapterIds().get(i);
            Chapters chapter = chapterMap.get(chapterId);
            if (chapter == null) {
                throw new ResourceNotFoundException("Capítulo não encontrado: " + chapterId);
            }
            chapter.setDisplayOrder(i + 1);
            reordered.add(chapter);
        }

        if (uniqueIds.size() != existingChapters.size()) {
            throw new BusinessRuleViolationException("A reordenação deve incluir todos os capítulos cadastrados");
        }

        chaptersRepository.saveAll(reordered);

        return reordered.stream()
                .map(cap -> new ChapterResponseDTO(cap, subtopicsRepository.countByChapterId(cap.getId())))
                .toList();
    }

    private Chapters findChapterOrThrow(Long id) {
        return chaptersRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Capítulo não encontrado"));
    }

    private void validateAdminPermission(User adminLogado) {
        if (adminLogado == null || adminLogado.getRole() != Roles.ADMIN) {
            throw new UnauthorizedOperationException("Apenas administradores podem realizar esta operação");
        }
        if (!adminLogado.isEnabled() || !adminLogado.isAccountNonLocked()) {
            throw new UnauthorizedOperationException("Conta administrativa inativa ou bloqueada");
        }
    }
}
