package com.example.minesweeper.dto;

public class DifficultyResponse {

    private String name;
    private int rows;
    private int cols;
    private int densityPercent;
    private int mines;
    private int multiplier;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getRows() {
        return rows;
    }

    public void setRows(int rows) {
        this.rows = rows;
    }

    public int getCols() {
        return cols;
    }

    public void setCols(int cols) {
        this.cols = cols;
    }

    public int getDensityPercent() {
        return densityPercent;
    }

    public void setDensityPercent(int densityPercent) {
        this.densityPercent = densityPercent;
    }

    public int getMines() {
        return mines;
    }

    public void setMines(int mines) {
        this.mines = mines;
    }

    public int getMultiplier() {
        return multiplier;
    }

    public void setMultiplier(int multiplier) {
        this.multiplier = multiplier;
    }
}
