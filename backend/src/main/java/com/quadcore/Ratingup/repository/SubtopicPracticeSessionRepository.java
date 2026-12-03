package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.board.SubtopicPracticeSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SubtopicPracticeSessionRepository extends JpaRepository<SubtopicPracticeSession,Long> {
    Optional<SubtopicPracticeSession> findByUserIdAndSubtopicId(Long userId, Long subtopicId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM SubtopicPracticeSession s WHERE s.subtopicId = :subtopicId")
    void deleteBySubtopicId(@Param("subtopicId") Long subtopicId);
}
