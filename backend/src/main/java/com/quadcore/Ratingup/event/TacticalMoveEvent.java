package com.quadcore.Ratingup.event;

public record TacticalMoveEvent(
        Long userId,
        boolean forkExecuted
) {
}
