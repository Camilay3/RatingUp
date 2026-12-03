package com.quadcore.Ratingup.repository;

import com.quadcore.Ratingup.model.book.Chapters;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ChaptersRepository extends JpaRepository<Chapters, Long> {
    @Query("SELECT c FROM Chapters c LEFT JOIN FETCH c.subtopics ORDER BY c.displayOrder ASC")
    List<Chapters> findAllByOrderbyOrderAsc();

    List<Chapters> findAllByOrderByDisplayOrderAsc();

    Optional<Chapters> findTopByOrderByDisplayOrderDesc();

    boolean existsByTitleIgnoreCase(String title);

    boolean existsByTitleIgnoreCaseAndIdNot(String title, Long id);

    @Modifying
    @Query("UPDATE Chapters c SET c.displayOrder = c.displayOrder + 1 WHERE c.displayOrder >= :displayOrder")
    void incrementDisplayOrderFrom(@Param("displayOrder") Integer displayOrder);

    @Modifying
    @Query("UPDATE Chapters c SET c.displayOrder = c.displayOrder - 1 WHERE c.displayOrder > :displayOrder")
    void decrementDisplayOrderAfter(@Param("displayOrder") Integer displayOrder);
}
