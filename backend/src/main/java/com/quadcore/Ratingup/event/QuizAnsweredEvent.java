package com.quadcore.Ratingup.event;

public record QuizAnsweredEvent(
        Long userId,
        Long subtopicId,
        boolean correct
) {
}
