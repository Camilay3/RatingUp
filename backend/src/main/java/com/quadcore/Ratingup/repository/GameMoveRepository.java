package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.game.GameMove;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GameMoveRepository extends JpaRepository<GameMove, Long> {

    List<GameMove> findByGameIdOrderByMoveNumberAsc(Long gameId);

    Optional<GameMove> findTopByGameIdOrderByMoveNumberDesc(Long gameId);

    long countByGameId(Long gameId);
}
