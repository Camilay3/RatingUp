package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.achievement.Achievement;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {
    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserIdAndIsCompletedTrue(Long userId);

    Optional<UserAchievement> findByUserIdAndAchievementId(Long userId, Long achievementId);

}
