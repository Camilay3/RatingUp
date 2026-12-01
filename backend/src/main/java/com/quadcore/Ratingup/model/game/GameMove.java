package com.quadcore.Ratingup.model.game;

import com.github.bhlangonijr.chesslib.Side;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "game_moves",
        uniqueConstraints = @UniqueConstraint(name = "uk_game_move_number", columnNames = {"game_id", "move_number"})
)
@Getter
@Setter
@NoArgsConstructor
public class GameMove {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "game_id", nullable = false)
    private Long gameId;

    @Column(name = "player_id", nullable = false)
    private Long playerId;

    @Column(name = "move_number", nullable = false)
    private int moveNumber;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private Side side;

    @Column(name = "from_square", length = 2, nullable = false)
    private String fromSquare;

    @Column(name = "to_square", length = 2, nullable = false)
    private String toSquare;

    @Column(length = 2)
    private String promotion;

    @Column(length = 10, nullable = false)
    private String uci;

    @Column(name = "fen_after", length = 100, nullable = false)
    private String fenAfter;

    @Column(name = "time_spent_ms", nullable = false)
    private long timeSpentMs;

    @Column(name = "remaining_time_ms", nullable = false)
    private long remainingTimeMs;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GameMove other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
