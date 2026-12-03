package com.quadcore.Ratingup.model.game;

import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "matchmaking_queue")
@Getter
@Setter
@NoArgsConstructor
public class MatchmakingQueueEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "initial_time_seconds", nullable = false)
    private int initialTimeSeconds;

    @Column(name = "increment_seconds", nullable = false)
    private int incrementSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "time_control_category", length = 20, nullable = false)
    private TimeControlCategory timeControlCategory;

    @Column(nullable = false)
    private int rating;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private MatchmakingStatus status = MatchmakingStatus.WAITING;

    @Column(name = "matched_game_id")
    private Long matchedGameId;

    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public TimeControlDTO timeControl() {
        return new TimeControlDTO(initialTimeSeconds, incrementSeconds);
    }

    public void applyTimeControl(TimeControlDTO tc) {
        this.initialTimeSeconds = tc.initialSeconds();
        this.incrementSeconds = tc.incrementSeconds();
        this.timeControlCategory = tc.category();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MatchmakingQueueEntry other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
