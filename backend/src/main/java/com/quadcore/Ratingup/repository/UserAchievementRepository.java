package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {
    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserIdAndIsCompletedTrue(Long userId);

    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserIdAndAchievementCategory(Long userId, AchievementCategory category);

    @EntityGraph(attributePaths = {"achievement"})
    List<UserAchievement> findByUserIdAndIsCompletedTrueAndAchievementCategory(
            Long userId,
            AchievementCategory category
    );

    Optional<UserAchievement> findByUserIdAndAchievementId(Long userId, Long achievementId);

    @EntityGraph(attributePaths = {"achievement"})
    Optional<UserAchievement> findByUserIdAndAchievementCode(Long userId, String code);

    long countByUserIdAndIsCompletedTrue(Long userId);

    /** Cria o registro inicial de progresso se ainda não existir (seguro contra concorrência). */
    @Modifying(flushAutomatically = true)
    @Query(value = """
        INSERT INTO user_achievements (user_id, achievement_id, current_progress, is_completed)
        VALUES (:userId, :achievementId, 0, FALSE)
        ON CONFLICT (user_id, achievement_id) DO NOTHING
        """, nativeQuery = true)
    void insertIfAbsent(@Param("userId") Long userId, @Param("achievementId") Long achievementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ua FROM user_achievements ua WHERE ua.user.id = :userId AND ua.achievement.id = :achievementId")
    Optional<UserAchievement> findForUpdate(@Param("userId") Long userId, @Param("achievementId") Long achievementId);
}
