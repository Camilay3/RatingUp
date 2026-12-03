package com.quadcore.Ratingup.model.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity(name = "user_achievement_sources")
@Table(name = "user_achievement_sources", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_achievement_source", columnNames = {"user_id", "achievement_code", "source_key"})
})
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UserAchievementSource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "achievement_code", nullable = false, length = 50)
    private String achievementCode;

    @Column(name = "source_key", nullable = false, length = 100)
    private String sourceKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
