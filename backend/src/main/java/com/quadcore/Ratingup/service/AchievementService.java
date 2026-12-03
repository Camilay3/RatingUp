package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.CreateAchievementRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.event.AchievementUnlockedEvent;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.model.achievement.Achievement;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import com.quadcore.Ratingup.repository.AchievementRepository;
import com.quadcore.Ratingup.repository.UserAchievementRepository;
import com.quadcore.Ratingup.repository.UserAchievementSourceRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class AchievementService {
    private static final Logger log = LoggerFactory.getLogger(AchievementService.class);

    private final UserRepository userRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final AchievementRepository achievementRepository;
    private final UserAchievementSourceRepository userAchievementSourceRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    public AchievementService(
            UserRepository userRepository,
            UserAchievementRepository userAchievementRepository,
            AchievementRepository achievementRepository,
            UserAchievementSourceRepository userAchievementSourceRepository,
            ApplicationEventPublisher applicationEventPublisher
    ) {
        this.userRepository = userRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.achievementRepository = achievementRepository;
        this.userAchievementSourceRepository = userAchievementSourceRepository;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Transactional(readOnly = true)
    public List<AchievementResponseDTO> listAchievements(AchievementCategory category) {
        return listAchievements(category, null);
    }

    @Transactional(readOnly = true)
    public List<AchievementResponseDTO> listAchievements(AchievementCategory category, AchievementType type) {
        List<Achievement> achievements;
        if (category != null && type != null) {
            achievements = achievementRepository.findByCategoryAndTypeOrderByIdAsc(category, type);
        } else if (category != null) {
            achievements = achievementRepository.findByCategoryOrderByIdAsc(category);
        } else if (type != null) {
            achievements = achievementRepository.findByTypeOrderByIdAsc(type);
        } else {
            achievements = achievementRepository.findAllByOrderByCategoryAscIdAsc();
        }
        return achievements.stream()
                .map(AchievementResponseDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public AchievementResponseDTO getAchievementByCode(String code) {
        Achievement achievement = achievementRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Conquista não encontrada.", "ACHIEVEMENT_NOT_FOUND"));
        return new AchievementResponseDTO(achievement);
    }

    @Transactional(readOnly = true)
    public List<UserAchievementResponseDTO> getUserAchievements(Long userId, boolean onlyCompleted) {
        return getUserAchievements(userId, onlyCompleted, null);
    }

    @Transactional(readOnly = true)
    public List<UserAchievementResponseDTO> getUserAchievements(
            Long userId,
            boolean onlyCompleted,
            AchievementCategory category
    ) {
        List<UserAchievement> items;
        if (onlyCompleted && category != null) {
            items = userAchievementRepository.findByUserIdAndIsCompletedTrueAndAchievementCategory(userId, category);
        } else if (onlyCompleted) {
            items = userAchievementRepository.findByUserIdAndIsCompletedTrue(userId);
        } else if (category != null) {
            items = userAchievementRepository.findByUserIdAndAchievementCategory(userId, category);
        } else {
            items = userAchievementRepository.findByUserId(userId);
        }
        return items.stream()
                .map(UserAchievementResponseDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserAchievementResponseDTO> getOtherUserAchievements(
            Long userId,
            boolean onlyCompleted,
            AchievementCategory category
    ) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Usuário não encontrado.", "USER_NOT_FOUND");
        }
        return getUserAchievements(userId, onlyCompleted, category);
    }

    @Transactional(readOnly = true)
    public List<String> getUnlockedTitles(Long userId) {
        Set<String> titles = new LinkedHashSet<>();
        titles.add(User.DEFAULT_TITLE);
        for (UserAchievement ua : userAchievementRepository.findByUserIdAndIsCompletedTrue(userId)) {
            if (ua.getAchievement() != null && ua.getAchievement().getRewardTitle() != null) {
                String rewardTitle = ua.getAchievement().getRewardTitle().trim();
                if (!rewardTitle.isEmpty()) {
                    titles.add(rewardTitle);
                }
            }
        }
        return List.copyOf(titles);
    }

    @Transactional
    public ProfileResponseDTO updateActiveTitle(Long userId, String rawTitle) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado.", "USER_NOT_FOUND"));

        String normalizedTitle = rawTitle == null ? "" : rawTitle.trim();
        List<String> unlockedTitles = getUnlockedTitles(userId);
        if (!unlockedTitles.contains(normalizedTitle)) {
            throw new BusinessRuleViolationException(
                    "Você ainda não desbloqueou este título.",
                    "TITLE_NOT_UNLOCKED"
            );
        }

        user.setActiveTitle(normalizedTitle);
        return new ProfileResponseDTO(userRepository.save(user));
    }

    @Transactional
    public AchievementResponseDTO createAchievement(CreateAchievementRequestDTO dto) {
        String normalizedCode = dto.code().trim().toUpperCase(Locale.ROOT);
        if (achievementRepository.existsByCode(normalizedCode)) {
            throw new ConflictException("Já existe uma conquista com o código informado.");
        }

        Achievement achievement = new Achievement();
        achievement.setCode(normalizedCode);
        achievement.setTitle(dto.title().trim());
        achievement.setDescription(dto.description().trim());
        achievement.setCategory(dto.category());
        achievement.setType(dto.type());
        achievement.setTargetValue(dto.targetValue());
        achievement.setRewardExperience(dto.rewardExperience());
        achievement.setRewardTitle(dto.rewardTitle() != null && !dto.rewardTitle().isBlank()
                ? dto.rewardTitle().trim()
                : null);

        return new AchievementResponseDTO(achievementRepository.save(achievement));
    }

    @Transactional
    public UserAchievement updateUserAchievement(Long userId, String achievementCode, int incrementProgress) {
        if (incrementProgress <= 0) {
            return userAchievementRepository.findByUserIdAndAchievementCode(userId, achievementCode).orElse(null);
        }

        Achievement achievement = achievementRepository.findByCode(achievementCode)
                .orElseThrow(() -> new ResourceNotFoundException("Conquista não encontrada.", "ACHIEVEMENT_NOT_FOUND"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado.", "USER_NOT_FOUND"));

        return applyIncrementalProgress(user, achievement, incrementProgress);
    }

    @Transactional
    public UserAchievement updateUserAchievementAbsolute(Long userId, String achievementCode, int observedValue) {
        if (observedValue <= 0) {
            return userAchievementRepository.findByUserIdAndAchievementCode(userId, achievementCode).orElse(null);
        }

        Achievement achievement = achievementRepository.findByCode(achievementCode)
                .orElseThrow(() -> new ResourceNotFoundException("Conquista não encontrada.", "ACHIEVEMENT_NOT_FOUND"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado.", "USER_NOT_FOUND"));

        return applyAbsoluteProgress(user, achievement, observedValue);
    }

    /**
     * Avalia conquista incremental a partir de evento de domínio com deduplicação por origem (sourceKey).
     * Não lança exceção se conquista ou usuário não forem encontrados, preservando o fluxo principal.
     */
    @Transactional
    public Optional<UserAchievement> evaluateIncremental(
            Long userId,
            String achievementCode,
            int incrementProgress,
            String sourceKey
    ) {
        if (userId == null || incrementProgress <= 0) {
            return Optional.empty();
        }

        Optional<Achievement> achievementOpt = achievementRepository.findByCode(achievementCode);
        if (achievementOpt.isEmpty()) {
            log.warn("Conquista {} não encontrada no catálogo para avaliação incremental.", achievementCode);
            return Optional.empty();
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Usuário {} não encontrado para avaliação da conquista {}.", userId, achievementCode);
            return Optional.empty();
        }

        if (sourceKey != null && !sourceKey.isBlank()) {
            int inserted = userAchievementSourceRepository.registerSourceIfAbsent(userId, achievementCode, sourceKey);
            if (inserted == 0) {
                return Optional.empty();
            }
        }

        return Optional.of(applyIncrementalProgress(userOpt.get(), achievementOpt.get(), incrementProgress));
    }

    /**
     * Avalia conquista de limiar/estado absoluto de forma monotônica e idempotente.
     * Não lança exceção se conquista ou usuário não forem encontrados.
     */
    @Transactional
    public Optional<UserAchievement> evaluateAbsolute(Long userId, String achievementCode, int observedValue) {
        if (userId == null || observedValue <= 0) {
            return Optional.empty();
        }

        Optional<Achievement> achievementOpt = achievementRepository.findByCode(achievementCode);
        if (achievementOpt.isEmpty()) {
            log.warn("Conquista {} não encontrada no catálogo para avaliação absoluta.", achievementCode);
            return Optional.empty();
        }

        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Usuário {} não encontrado para avaliação da conquista {}.", userId, achievementCode);
            return Optional.empty();
        }

        return Optional.of(applyAbsoluteProgress(userOpt.get(), achievementOpt.get(), observedValue));
    }

    private UserAchievement applyIncrementalProgress(User user, Achievement achievement, int incrementProgress) {
        UserAchievement userAchievement = lockOrCreateProgress(user, achievement);
        if (userAchievement.isCompleted()) {
            return userAchievement;
        }

        int updatedProgress = Math.min(
                achievement.getTargetValue(),
                userAchievement.getCurrentProgress() + incrementProgress
        );
        userAchievement.setCurrentProgress(updatedProgress);
        completeIfReached(user, achievement, userAchievement);
        return userAchievementRepository.save(userAchievement);
    }

    private UserAchievement applyAbsoluteProgress(User user, Achievement achievement, int observedValue) {
        UserAchievement userAchievement = lockOrCreateProgress(user, achievement);
        if (userAchievement.isCompleted()) {
            return userAchievement;
        }

        int targetProgress = Math.min(achievement.getTargetValue(), observedValue);
        if (targetProgress <= userAchievement.getCurrentProgress()) {
            return userAchievement;
        }

        userAchievement.setCurrentProgress(targetProgress);
        completeIfReached(user, achievement, userAchievement);
        return userAchievementRepository.save(userAchievement);
    }

    private UserAchievement lockOrCreateProgress(User user, Achievement achievement) {
        userAchievementRepository.insertIfAbsent(user.getId(), achievement.getId());
        return userAchievementRepository
                .findForUpdate(user.getId(), achievement.getId())
                .orElseGet(() -> {
                    UserAchievement empty = new UserAchievement();
                    empty.setUser(user);
                    empty.setAchievement(achievement);
                    empty.setCurrentProgress(0);
                    empty.setCompleted(false);
                    return empty;
                });
    }

    private void completeIfReached(User user, Achievement achievement, UserAchievement userAchievement) {
        if (userAchievement.getCurrentProgress() >= achievement.getTargetValue()) {
            userAchievement.setCompleted(true);
            userAchievement.setCompletedAt(LocalDateTime.now());

            user.setExperience(user.getExperience() + achievement.getRewardExperience());
            userRepository.save(user);

            applicationEventPublisher.publishEvent(new AchievementUnlockedEvent(user, achievement));
        }
    }
}
