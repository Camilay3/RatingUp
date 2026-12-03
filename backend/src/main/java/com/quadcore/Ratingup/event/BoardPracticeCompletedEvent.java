package com.quadcore.Ratingup.event;

public record BoardPracticeCompletedEvent(
        Long userId,
        Long subtopicId
) {
}
