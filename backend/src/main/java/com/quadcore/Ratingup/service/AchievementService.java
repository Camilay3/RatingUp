package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.CreateAchievementRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.event.AchievementUnlockedEvent;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.model.achievement.Achievement;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import com.quadcore.Ratingup.repository.AchievementRepository;
import com.quadcore.Ratingup.repository.UserAchievementRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AchievementService {
    private final UserRepository userRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final AchievementRepository achievementRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    public AchievementService(
            UserRepository userRepository,
            UserAchievementRepository userAchievementRepository,
            AchievementRepository achievementRepository,
            ApplicationEventPublisher applicationEventPublisher
    ) {
        this.userRepository = userRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.achievementRepository = achievementRepository;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Transactional(readOnly = true)
    public List<AchievementResponseDTO> listAchievements(AchievementCategory category) {
        List<Achievement> achievements = category != null
                ? achievementRepository.findByCategoryOrderByIdAsc(category)
                : achievementRepository.findAllByOrderByCategoryAscIdAsc();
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
        List<UserAchievement> items = onlyCompleted
                ? userAchievementRepository.findByUserIdAndIsCompletedTrue(userId)
                : userAchievementRepository.findByUserId(userId);
        return items.stream()
                .map(UserAchievementResponseDTO::new)
                .toList();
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
        Achievement achievement = achievementRepository.findByCode(achievementCode)
                .orElseThrow(() -> new RuntimeException("Conquista não encontrada."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));

        UserAchievement userAchievement = userAchievementRepository
                .findByUserIdAndAchievementId(userId, achievement.getId())
                .orElseGet(() -> {
                    UserAchievement newAchievement = new UserAchievement();
                    newAchievement.setUser(user);
                    newAchievement.setAchievement(achievement);
                    newAchievement.setCurrentProgress(0);
                    newAchievement.setCompleted(false);
                    return newAchievement;
                });

        if (userAchievement.isCompleted()){
            return userAchievement;
        }

        userAchievement.setCurrentProgress(userAchievement.getCurrentProgress() + incrementProgress);

        if (userAchievement.getCurrentProgress() >= achievement.getTargetValue()){
            userAchievement.setCompleted(true);
            userAchievement.setCompletedAt(LocalDateTime.now());

            user.setExperience(user.getExperience() + achievement.getRewardExperience());
            userRepository.save(user);

            applicationEventPublisher.publishEvent(new AchievementUnlockedEvent(user, achievement));
        }
        return userAchievementRepository.save(userAchievement);
    }
}
