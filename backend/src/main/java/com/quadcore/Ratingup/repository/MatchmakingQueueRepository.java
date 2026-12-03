package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.model.game.MatchmakingQueueEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchmakingQueueRepository extends JpaRepository<MatchmakingQueueEntry, Long> {

    Optional<MatchmakingQueueEntry> findByUserIdAndStatus(Long userId, MatchmakingStatus status);

    boolean existsByUserIdAndStatus(Long userId, MatchmakingStatus status);

    List<MatchmakingQueueEntry> findByStatusAndInitialTimeSecondsAndIncrementSecondsOrderByJoinedAtAsc(
            MatchmakingStatus status, int initialTimeSeconds, int incrementSeconds);

    List<MatchmakingQueueEntry> findByStatusOrderByJoinedAtAsc(MatchmakingStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT q FROM MatchmakingQueueEntry q
            WHERE q.status = :status
              AND q.initialTimeSeconds = :initialTimeSeconds
              AND q.incrementSeconds = :incrementSeconds
              AND q.userId <> :userId
            ORDER BY q.joinedAt ASC
            """)
    List<MatchmakingQueueEntry> findWaitingCandidatesForUpdate(
            @Param("status") MatchmakingStatus status,
            @Param("initialTimeSeconds") int initialTimeSeconds,
            @Param("incrementSeconds") int incrementSeconds,
            @Param("userId") Long userId);
}
