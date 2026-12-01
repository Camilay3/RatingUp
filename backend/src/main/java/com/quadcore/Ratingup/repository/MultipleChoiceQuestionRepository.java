package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.board.MultipleChoiceQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MultipleChoiceQuestionRepository extends JpaRepository<MultipleChoiceQuestion, Long> {
    Optional<MultipleChoiceQuestion> findBySubtopicId(Long subtopicId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MultipleChoiceQuestion q WHERE q.subtopic.id = :subtopicId")
    void deleteBySubtopicId(@Param("subtopicId") Long subtopicId);
}