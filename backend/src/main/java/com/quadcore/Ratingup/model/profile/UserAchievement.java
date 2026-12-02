package com.quadcore.Ratingup.model.profile;

import com.quadcore.Ratingup.model.achievement.Achievement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity(name = "user_achievements")
@Table(name = "user_achievements", uniqueConstraints = {
        @UniqueConstraint(name = "unique_key_user_achievement", columnNames = {"user_id", "achievement_id"})
})
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UserAchievement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "achievement_id", nullable = false)
    private Achievement achievement;

    @Column(name = "current_progress", nullable = false)
    private int currentProgress = 0;

    @Column(name = "is_completed", nullable = false)
    private boolean isCompleted = false;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    @PreUpdate
    void touchUpdatedAt() {
        this.updatedAt = LocalDateTime.now();
    }

    /** Calcula o percentual de progresso limitado entre 0 e 100. */
    public int getProgressPercentage() {
        if (achievement == null || achievement.getTargetValue() <= 0) {
            return 0;
        }
        int percentage = (int) Math.round((currentProgress * 100.0) / achievement.getTargetValue());
        return Math.min(100, Math.max(0, percentage));
    }
}
