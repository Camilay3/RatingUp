package com.quadcore.Ratingup.event;

public record LessonCompletedEvent(
        Long userId,
        int chapter,
        int subtopic,
        boolean chapterCompleted
) {
}
