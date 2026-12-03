package com.example.minesweeper;

import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.service.ScoreService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScoreServiceTests {

    @Test
    void calculatesExampleScore() {
        assertEquals(960,
                ScoreService.calculateScore(Difficulty.BEGINNER, true, 80, 60, 0));
    }

    @Test
    void neverReturnsNegativeScore() {
        assertEquals(0,
                ScoreService.calculateScore(Difficulty.BEGINNER, false, 0, 10000, 0));
    }

    @Test
    void appliesDifficultyMultiplier() {
        assertEquals(4,
                ScoreService.calculateScore(Difficulty.BEGINNER, false, 4, 0, 0));
        assertEquals(8,
                ScoreService.calculateScore(Difficulty.INTERMEDIATE, false, 4, 0, 0));
    }

    @Test
    void appliesHintPenalty() {
        assertEquals(400,
                ScoreService.calculateScore(Difficulty.BEGINNER, false, 400, 0, 0));
        assertEquals(300,
                ScoreService.calculateScore(Difficulty.BEGINNER, false, 400, 0, 1));
    }
}
