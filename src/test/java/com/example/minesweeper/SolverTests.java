package com.example.minesweeper;

import com.example.minesweeper.solver.Position;
import com.example.minesweeper.solver.Solver;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SolverTests {

    private final Solver solver = new Solver();

    @Test
    void findsMineBesideNumber() {
        assertEquals(List.of(new Position(0, 1)),
                solver.findMines(List.of(List.of("1", "H"))));
    }

    @Test
    void findsSafeCellsFromFlag() {
        assertEquals(List.of(new Position(1, 0), new Position(1, 1)),
                solver.findSafeCells(List.of(List.of("1", "F"), List.of("H", "H"))));
    }

    @Test
    void findsSafeCellAfterKnownMine() {
        assertEquals(List.of(new Position(0, 3)),
                solver.findSafeCells(List.of(List.of("1", "H", "1", "H"))));
    }

    @Test
    void returnsNoResultsForUnknownBoard() {
        assertTrue(solver.findMines(List.of(List.of("H", "H"), List.of("H", "H"))).isEmpty());
        assertTrue(solver.findSafeCells(List.of(List.of("H", "H"), List.of("H", "H"))).isEmpty());
    }

    @Test
    void handlesEmptyBoard() {
        assertTrue(solver.findMines(List.of()).isEmpty());
        assertTrue(solver.findSafeCells(List.of()).isEmpty());
    }
}
