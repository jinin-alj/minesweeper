package com.example.minesweeper.solver;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class Solver {

    public List<Position> findMines(List<List<String>> board) {
        List<Position> result = new ArrayList<>();
        if (board.isEmpty()) {
            return result;
        }
        int rows = board.size();
        int cols = board.get(0).size();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                String symbol = board.get(row).get(col);
                if (!isNumber(symbol)) {
                    continue;
                }
                int number = Integer.parseInt(symbol);
                List<Position> hidden = new ArrayList<>();
                int flagged = 0;
                for (Position neighbour : neighbours(row, col, rows, cols)) {
                    String neighbourSymbol = board.get(neighbour.getRow()).get(neighbour.getCol());
                    if ("H".equals(neighbourSymbol)) {
                        hidden.add(neighbour);
                    } else if ("F".equals(neighbourSymbol)) {
                        flagged++;
                    }
                }
                if (!hidden.isEmpty() && number == hidden.size() + flagged) {
                    for (Position mine : hidden) {
                        if (!result.contains(mine)) {
                            result.add(mine);
                        }
                    }
                }
            }
        }
        return result;
    }

    public List<Position> findSafeCells(List<List<String>> board) {
        List<Position> result = new ArrayList<>();
        if (board.isEmpty()) {
            return result;
        }
        List<Position> knownMines = findMines(board);
        int rows = board.size();
        int cols = board.get(0).size();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                String symbol = board.get(row).get(col);
                if (!isNumber(symbol)) {
                    continue;
                }
                int number = Integer.parseInt(symbol);
                int minesAround = 0;
                List<Position> unknown = new ArrayList<>();
                for (Position neighbour : neighbours(row, col, rows, cols)) {
                    String neighbourSymbol = board.get(neighbour.getRow()).get(neighbour.getCol());
                    if ("F".equals(neighbourSymbol) || knownMines.contains(neighbour)) {
                        minesAround++;
                    } else if ("H".equals(neighbourSymbol) && !knownMines.contains(neighbour)) {
                        unknown.add(neighbour);
                    }
                }
                if (!unknown.isEmpty() && number == minesAround) {
                    for (Position safe : unknown) {
                        if (!result.contains(safe)) {
                            result.add(safe);
                        }
                    }
                }
            }
        }
        return result;
    }

    private boolean isNumber(String symbol) {
        return symbol.length() == 1 && Character.isDigit(symbol.charAt(0));
    }

    private List<Position> neighbours(int row, int col, int rows, int cols) {
        List<Position> positions = new ArrayList<>();
        for (int rowOffset = -1; rowOffset <= 1; rowOffset++) {
            for (int colOffset = -1; colOffset <= 1; colOffset++) {
                int neighbourRow = row + rowOffset;
                int neighbourCol = col + colOffset;
                if (rowOffset == 0 && colOffset == 0) {
                    continue;
                }
                if (neighbourRow >= 0 && neighbourRow < rows
                        && neighbourCol >= 0 && neighbourCol < cols) {
                    positions.add(new Position(neighbourRow, neighbourCol));
                }
            }
        }
        return positions;
    }
}
