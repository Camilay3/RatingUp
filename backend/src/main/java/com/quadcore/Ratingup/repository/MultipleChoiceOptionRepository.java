package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.board.MultipleChoiceOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MultipleChoiceOptionRepository extends JpaRepository<MultipleChoiceOption, Long> {

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MultipleChoiceOption o WHERE o.question.id = :questionId")
    void deleteByQuestionId(@Param("questionId") Long questionId);
}
