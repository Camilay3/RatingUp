package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.profile.UserAchievementSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAchievementSourceRepository extends JpaRepository<UserAchievementSource, Long> {
    @Modifying(flushAutomatically = true)
    @Query(value = """
        INSERT INTO user_achievement_sources (user_id, achievement_code, source_key)
        VALUES (:userId, :achievementCode, :sourceKey)
        ON CONFLICT (user_id, achievement_code, source_key) DO NOTHING
        """, nativeQuery = true)
    int registerSourceIfAbsent(
            @Param("userId") Long userId,
            @Param("achievementCode") String achievementCode,
            @Param("sourceKey") String sourceKey
    );
}
