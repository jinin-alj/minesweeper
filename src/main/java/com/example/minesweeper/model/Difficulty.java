package com.example.minesweeper.model;

import com.example.minesweeper.exception.InvalidRequestException;

import java.util.ArrayList;
import java.util.List;

public enum Difficulty {

    BEGINNER(10, 10, 20, 1),
    INTERMEDIATE(20, 20, 21, 2),
    ADVANCED(30, 30, 22, 3),
    EXPERT(40, 40, 23, 4),
    IMPOSSIBLE(50, 50, 25, 5);

    private final int rows;
    private final int cols;
    private final int densityPercent;
    private final int multiplier;

    Difficulty(int rows, int cols, int densityPercent, int multiplier) {
        this.rows = rows;
        this.cols = cols;
        this.densityPercent = densityPercent;
        this.multiplier = multiplier;
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }

    public int getDensityPercent() {
        return densityPercent;
    }

    public int getMultiplier() {
        return multiplier;
    }

    // Every preset gives a whole number today; rounding keeps the count right if a preset changes.
    public int getMines() {
        return (int) Math.round(rows * cols * densityPercent / 100.0);
    }

    // A loop instead of valueOf, so an unknown name isn't handled by catching an exception.
    public static Difficulty fromText(String text) {
        if (text == null) {
            throw new InvalidRequestException("difficulty is required");
        }
        String cleaned = text.trim().toUpperCase();
        for (Difficulty difficulty : values()) {
            if (difficulty.name().equals(cleaned)) {
                return difficulty;
            }
        }
        throw new InvalidRequestException("difficulty must be one of: " + allNames());
    }

    private static String allNames() {
        List<String> names = new ArrayList<>();
        for (Difficulty difficulty : values()) {
            names.add(difficulty.name());
        }
        return String.join(", ", names);
    }
}
