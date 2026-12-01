package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.board.MultipleChoiceOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MultipleChoiceOptionRepository extends JpaRepository<MultipleChoiceOption, Long> {

    List<MultipleChoiceOption> findByQuestionIdOrderByIdAsc(Long questionId);

    boolean existsByQuestionIdAndOptionTextIgnoreCase(Long questionId, String optionText);

    boolean existsByQuestionIdAndOptionTextIgnoreCaseAndIdNot(Long questionId, String optionText, Long id);

    boolean existsByQuestionIdAndIsCorrectTrue(Long questionId);

    boolean existsByQuestionIdAndIsCorrectTrueAndIdNot(Long questionId, Long id);

    long countByQuestionId(Long questionId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MultipleChoiceOption o WHERE o.question.id = :questionId")
    void deleteByQuestionId(@Param("questionId") Long questionId);
}
