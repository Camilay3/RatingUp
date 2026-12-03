package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.book.AdminSubtopicRequestDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicResponseDTO;
import com.quadcore.Ratingup.dto.book.AdminSubtopicUpdateRequestDTO;
import com.quadcore.Ratingup.dto.book.SubtopicReorderRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.FieldValidationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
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
public class AdminSubtopicService {

    private final SubtopicsRepository subtopicsRepository;
    private final ChaptersRepository chaptersRepository;
    private final SubtopicPracticeSessionRepository subtopicPracticeSessionRepository;
    private final MultipleChoiceQuestionRepository multipleChoiceQuestionRepository;
    private final MultipleChoiceOptionRepository multipleChoiceOptionRepository;
    private final ProgressRepository progressRepository;

    public AdminSubtopicService(
            SubtopicsRepository subtopicsRepository,
            ChaptersRepository chaptersRepository,
            SubtopicPracticeSessionRepository subtopicPracticeSessionRepository,
            MultipleChoiceQuestionRepository multipleChoiceQuestionRepository,
            MultipleChoiceOptionRepository multipleChoiceOptionRepository,
            ProgressRepository progressRepository) {
        this.subtopicsRepository = subtopicsRepository;
        this.chaptersRepository = chaptersRepository;
        this.subtopicPracticeSessionRepository = subtopicPracticeSessionRepository;
        this.multipleChoiceQuestionRepository = multipleChoiceQuestionRepository;
        this.multipleChoiceOptionRepository = multipleChoiceOptionRepository;
        this.progressRepository = progressRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminSubtopicResponseDTO> listSubtopics(Long chapterId, User adminLogado) {
        validateAdminPermission(adminLogado);

        List<Subtopics> subtopics;
        if (chapterId != null) {
            if (!chaptersRepository.existsById(chapterId)) {
                throw new ResourceNotFoundException("Capítulo não encontrado");
            }
            subtopics = subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(chapterId);
        } else {
            subtopics = subtopicsRepository.findAllByOrderByChapter_DisplayOrderAscDisplayOrderAsc();
        }

        return subtopics.stream()
                .map(AdminSubtopicResponseDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminSubtopicResponseDTO getSubtopicById(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        return new AdminSubtopicResponseDTO(findSubtopicOrThrow(id));
    }

    @Transactional
    public AdminSubtopicResponseDTO createSubtopic(AdminSubtopicRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (dto.chapterId() == null) {
            throw new FieldValidationException("chapterId", "O ID do capítulo é obrigatório");
        }
        String trimmedTitle = dto.title() == null ? "" : dto.title().trim();
        if (trimmedTitle.isEmpty()) {
            throw new FieldValidationException("title", "O título do subtópico é obrigatório");
        }
        if (dto.type() == null) {
            throw new FieldValidationException("type", "O tipo do subtópico é obrigatório");
        }

        Chapters chapter = chaptersRepository.findById(dto.chapterId())
                .orElseThrow(() -> new ResourceNotFoundException("Capítulo não encontrado"));

        if (subtopicsRepository.existsByChapter_IdAndTitleIgnoreCase(dto.chapterId(), trimmedTitle)) {
            throw new ConflictException(
                    "Já existe um subtópico com este título neste capítulo",
                    List.of("Título já cadastrado no capítulo"));
        }

        int maxOrder = subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(dto.chapterId())
                .map(Subtopics::getDisplayOrder)
                .orElse(0);

        int targetOrder = resolveTargetOrder(dto.displayOrder(), maxOrder);
        if (targetOrder <= maxOrder) {
            subtopicsRepository.incrementDisplayOrderFrom(dto.chapterId(), targetOrder);
        }

        Subtopics subtopic = Subtopics.builder()
                .title(trimmedTitle)
                .type(dto.type())
                .displayOrder(targetOrder)
                .chapter(chapter)
                .build();

        return new AdminSubtopicResponseDTO(subtopicsRepository.save(subtopic));
    }

    @Transactional
    public AdminSubtopicResponseDTO updateSubtopic(Long id, AdminSubtopicUpdateRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(id);
        Chapters oldChapter = subtopic.getChapter();
        Long oldChapterId = oldChapter.getId();
        Integer oldOrder = subtopic.getDisplayOrder();

        boolean chapterChanged = dto.chapterId() != null && !dto.chapterId().equals(oldChapterId);
        Long targetChapterId = chapterChanged ? dto.chapterId() : oldChapterId;

        if (dto.title() != null) {
            String trimmedTitle = dto.title().trim();
            if (trimmedTitle.isEmpty()) {
                throw new FieldValidationException("title", "O título do subtópico não pode ser vazio");
            }
            if (subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(targetChapterId, trimmedTitle, id)) {
                throw new ConflictException(
                        "Já existe um subtópico com este título neste capítulo",
                        List.of("Título já cadastrado no capítulo"));
            }
            subtopic.setTitle(trimmedTitle);
        } else if (chapterChanged
                && subtopicsRepository.existsByChapter_IdAndTitleIgnoreCaseAndIdNot(
                        targetChapterId, subtopic.getTitle(), id)) {
            throw new ConflictException(
                    "Já existe um subtópico com este título neste capítulo",
                    List.of("Título já cadastrado no capítulo"));
        }

        if (dto.type() != null) {
            subtopic.setType(dto.type());
        }

        if (chapterChanged) {
            Chapters newChapter = chaptersRepository.findById(targetChapterId)
                    .orElseThrow(() -> new ResourceNotFoundException("Capítulo não encontrado"));

            int newMaxOrder = subtopicsRepository.findTopByChapter_IdOrderByDisplayOrderDesc(targetChapterId)
                    .map(Subtopics::getDisplayOrder)
                    .orElse(0);

            int targetOrder = resolveTargetOrder(dto.displayOrder(), newMaxOrder);
            if (targetOrder <= newMaxOrder) {
                subtopicsRepository.incrementDisplayOrderFrom(targetChapterId, targetOrder);
            }

            subtopic.setChapter(newChapter);
            subtopic.setDisplayOrder(targetOrder);
            subtopicsRepository.saveAndFlush(subtopic);

            subtopicsRepository.decrementDisplayOrderAfter(oldChapterId, oldOrder);
            long remainingOldChapter = subtopicsRepository.countByChapterId(oldChapterId);
            adjustUsersProgressAfterRemoval(oldChapter.getDisplayOrder(), oldOrder, remainingOldChapter);
        } else if (dto.displayOrder() != null && !dto.displayOrder().equals(oldOrder)) {
            List<Subtopics> chapterSubtopics = new ArrayList<>(
                    subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(oldChapterId));
            if (dto.displayOrder() < 1 || dto.displayOrder() > chapterSubtopics.size()) {
                throw new BusinessRuleViolationException(
                        "Ordem inválida. Informe um valor entre 1 e " + chapterSubtopics.size());
            }

            chapterSubtopics.removeIf(s -> s.getId().equals(id));
            chapterSubtopics.add(dto.displayOrder() - 1, subtopic);

            for (int i = 0; i < chapterSubtopics.size(); i++) {
                chapterSubtopics.get(i).setDisplayOrder(i + 1);
            }
            subtopicsRepository.saveAll(chapterSubtopics);
        } else {
            subtopicsRepository.save(subtopic);
        }

        return new AdminSubtopicResponseDTO(subtopic);
    }

    @Transactional
    public void deleteSubtopic(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(id);
        Chapters chapter = subtopic.getChapter();
        Long chapterId = chapter.getId();
        Integer chapterOrder = chapter.getDisplayOrder();
        Integer deletedOrder = subtopic.getDisplayOrder();

        subtopicPracticeSessionRepository.deleteBySubtopicId(id);

        multipleChoiceQuestionRepository.findBySubtopicId(id).ifPresent(question -> {
            multipleChoiceOptionRepository.deleteByQuestionId(question.getId());
            multipleChoiceQuestionRepository.deleteBySubtopicId(id);
        });

        subtopicsRepository.delete(subtopic);
        subtopicsRepository.flush();

        subtopicsRepository.decrementDisplayOrderAfter(chapterId, deletedOrder);

        long remainingCount = subtopicsRepository.countByChapterId(chapterId);
        adjustUsersProgressAfterRemoval(chapterOrder, deletedOrder, remainingCount);
    }

    @Transactional
    public List<AdminSubtopicResponseDTO> reorderSubtopics(SubtopicReorderRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (dto == null || dto.chapterId() == null) {
            throw new FieldValidationException("chapterId", "O ID do capítulo é obrigatório");
        }
        if (dto.subtopicIds() == null || dto.subtopicIds().isEmpty()) {
            throw new FieldValidationException("subtopicIds", "A lista de IDs dos subtópicos é obrigatória");
        }
        for (Long subtopicId : dto.subtopicIds()) {
            if (subtopicId == null) {
                throw new FieldValidationException("subtopicIds", "ID do subtópico não pode ser nulo");
            }
        }
        if (!chaptersRepository.existsById(dto.chapterId())) {
            throw new ResourceNotFoundException("Capítulo não encontrado");
        }

        Set<Long> uniqueIds = new LinkedHashSet<>(dto.subtopicIds());
        if (uniqueIds.size() != dto.subtopicIds().size()) {
            throw new BusinessRuleViolationException("A lista contém IDs de subtópicos duplicados");
        }

        List<Subtopics> existingSubtopics = subtopicsRepository.findByChapter_IdOrderByDisplayOrderAsc(dto.chapterId());
        Map<Long, Subtopics> subtopicMap = existingSubtopics.stream()
                .collect(Collectors.toMap(Subtopics::getId, Function.identity()));

        List<Subtopics> reordered = new ArrayList<>(dto.subtopicIds().size());
        for (int i = 0; i < dto.subtopicIds().size(); i++) {
            Long subtopicId = dto.subtopicIds().get(i);
            Subtopics subtopic = subtopicMap.get(subtopicId);
            if (subtopic == null) {
                throw new ResourceNotFoundException(
                        "Subtópico não encontrado no capítulo informado: " + subtopicId);
            }
            subtopic.setDisplayOrder(i + 1);
            reordered.add(subtopic);
        }

        if (uniqueIds.size() != existingSubtopics.size()) {
            throw new BusinessRuleViolationException("A reordenação deve incluir todos os subtópicos do capítulo");
        }

        subtopicsRepository.saveAll(reordered);

        return reordered.stream()
                .map(AdminSubtopicResponseDTO::new)
                .toList();
    }

    private int resolveTargetOrder(Integer requestedOrder, int maxOrder) {
        if (requestedOrder == null) {
            return maxOrder + 1;
        }
        if (requestedOrder < 1 || requestedOrder > maxOrder + 1) {
            throw new BusinessRuleViolationException(
                    "Ordem inválida. Informe um valor entre 1 e " + (maxOrder + 1));
        }
        return requestedOrder;
    }

    private void adjustUsersProgressAfterRemoval(
            Integer chapterDisplayOrder,
            Integer removedOrder,
            long remainingSubtopics) {
        List<Progress> affected = progressRepository.findByChapters(chapterDisplayOrder);
        if (affected.isEmpty()) {
            return;
        }

        for (Progress progress : affected) {
            int current = progress.getSubtopics();
            if (remainingSubtopics <= 0) {
                progress.setSubtopics(1);
            } else {
                if (current > removedOrder) {
                    current = current - 1;
                }
                if (current > remainingSubtopics) {
                    current = (int) remainingSubtopics;
                }
                progress.setSubtopics(Math.max(1, current));
            }
        }

        progressRepository.saveAll(affected);
    }

    private Subtopics findSubtopicOrThrow(Long id) {
        return subtopicsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subtópico não encontrado"));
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
