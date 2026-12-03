package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.progresso.ProgressResponseDTO;
import com.quadcore.Ratingup.dto.progresso.ProgressUpdateDTO;
import com.quadcore.Ratingup.event.LessonCompletedEvent;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.mapper.ProgressoMapper;
import com.quadcore.Ratingup.model.book.Chapters;
import com.quadcore.Ratingup.model.book.Subtopics;
import com.quadcore.Ratingup.model.profile.Progress;
import com.quadcore.Ratingup.repository.ChaptersRepository;
import com.quadcore.Ratingup.repository.ProgressRepository;
import com.quadcore.Ratingup.repository.SubtopicsRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class ProgressService {

    private final ProgressRepository progressRepository;
    private final SubtopicsRepository subtopicsRepository;
    private final ChaptersRepository chaptersRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    public ProgressService(
            ProgressRepository progressRepository,
            SubtopicsRepository subtopicsRepository,
            ChaptersRepository chaptersRepository,
            ApplicationEventPublisher applicationEventPublisher
    ) {
        this.progressRepository = progressRepository;
        this.subtopicsRepository = subtopicsRepository;
        this.chaptersRepository = chaptersRepository;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    public ProgressResponseDTO allowedPhases(String userEmail) {
        Progress progress = progressRepository.findByUserEmail(userEmail).orElseThrow(() -> new EntityNotFoundException("Progresso não encontrado"));
        ProgressResponseDTO dto = new ProgressResponseDTO(
                progress.getUser().getId(),
                progress.getChapters(),
                progress.getSubtopics());

        return dto;
    }

    @Transactional
    public ProgressResponseDTO updateCurrentPhase(String userEmail, ProgressUpdateDTO dto) {
        Progress progressoUser = progressRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new EntityNotFoundException("Progresso não encontrado"));

        Chapters lastChapter = chaptersRepository
                .findTopByOrderByDisplayOrderDesc()
                .orElseThrow(() -> new EntityNotFoundException("Capítulo não encontrado"));
        int maxChapter = lastChapter.getDisplayOrder();

        Subtopics lastSubtopic = subtopicsRepository
                .findTopByChapterIdOrderByDisplayOrderDesc(dto.chapter())
                .orElseThrow(() -> new EntityNotFoundException("Capítulo não encontrado"));
        int maxSubtopic = lastSubtopic.getDisplayOrder();

        if (dto.chapter() == maxChapter &&
            dto.subtopic() == maxSubtopic) {
            throw new BusinessRuleViolationException("Progresso máximo alcançado!", "MAX_PROGRESS_REACHED");
        }
        else if (dto.chapter() < progressoUser.getChapters() ||
                dto.subtopic() < progressoUser.getSubtopics()) {
            throw new BusinessRuleViolationException("Fase já concluída.", "PHASE_ALREADY_COMPLETED");
        }
        else if (!Objects.equals(dto.chapter(), progressoUser.getChapters()) ||
                !Objects.equals(dto.subtopic(), progressoUser.getSubtopics())) {
            throw new BusinessRuleViolationException("Progresso inválido", "INVALID_PROGRESS");
        }

        boolean chapterCompleted = dto.subtopic() >= maxSubtopic;
        if (dto.subtopic() < maxSubtopic) {
            progressoUser.setSubtopics(progressoUser.getSubtopics() + 1);
        } else {
            progressoUser.setChapters(progressoUser.getChapters() + 1);
            progressoUser.setSubtopics(1);
        }

        Progress progress = progressRepository.save(progressoUser);
        applicationEventPublisher.publishEvent(new LessonCompletedEvent(
                progress.getUser().getId(),
                dto.chapter(),
                dto.subtopic(),
                chapterCompleted
        ));

        return ProgressoMapper.toResponse(progress);
    }
}
