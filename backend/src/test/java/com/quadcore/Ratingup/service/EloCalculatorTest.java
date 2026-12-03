package com.quadcore.Ratingup.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EloCalculatorTest {

    private final EloCalculator calculator = new EloCalculator();

    @Test
    void choosesFideKFactorByGamesPlayedAndRating() {
        assertEquals(40, calculator.kFactor(0, 400));
        assertEquals(40, calculator.kFactor(29, 2500));
        assertEquals(20, calculator.kFactor(30, 1800));
        assertEquals(20, calculator.kFactor(100, 2399));
        assertEquals(10, calculator.kFactor(30, 2400));
    }

    @Test
    void computesExpectedScoreAndRatingDelta() {
        assertEquals(0.5, calculator.expectedScore(1200, 1200), 1e-6);
        assertEquals(1.0 / 11.0, calculator.expectedScore(1000, 1400), 1e-6);

        int drawEqual = calculator.delta(1200, 1200, 0.5, 40);
        assertEquals(0, drawEqual);

        int winAgainstStronger = calculator.delta(1000, 1400, 1.0, 10);
        int winAgainstWeaker = calculator.delta(1400, 1000, 1.0, 10);
        assertTrue(winAgainstStronger > winAgainstWeaker);

        int lossDelta = calculator.delta(1200, 1200, 0.0, 40);
        assertEquals(-10, lossDelta);
    }
}
