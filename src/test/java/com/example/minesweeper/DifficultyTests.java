package com.example.minesweeper;

import com.example.minesweeper.exception.InvalidRequestException;
import com.example.minesweeper.model.Difficulty;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DifficultyTests {

    @Test
    void mineCountsAreCorrect() {
        assertEquals(20, Difficulty.BEGINNER.getMines());
        assertEquals(84, Difficulty.INTERMEDIATE.getMines());
        assertEquals(198, Difficulty.ADVANCED.getMines());
        assertEquals(368, Difficulty.EXPERT.getMines());
        assertEquals(625, Difficulty.IMPOSSIBLE.getMines());
    }

    @Test
    void fromTextAcceptsCaseAndWhitespace() {
        assertEquals(Difficulty.EXPERT, Difficulty.fromText("expert"));
        assertEquals(Difficulty.EXPERT, Difficulty.fromText(" Expert "));
    }

    @Test
    void fromTextRejectsInvalidValues() {
        assertThrows(InvalidRequestException.class, () -> Difficulty.fromText(null));
        assertThrows(InvalidRequestException.class, () -> Difficulty.fromText(""));
        assertThrows(InvalidRequestException.class, () -> Difficulty.fromText("EXPRT"));
    }
}
