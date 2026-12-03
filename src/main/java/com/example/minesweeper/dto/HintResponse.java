package com.example.minesweeper.dto;

public class HintResponse {

    private int row;
    private int col;
    private String reason;
    private int hintsLeft;

    public HintResponse() {
    }

    public HintResponse(int row, int col, String reason, int hintsLeft) {
        this.row = row;
        this.col = col;
        this.reason = reason;
        this.hintsLeft = hintsLeft;
    }

    public int getRow() {
        return row;
    }

    public void setRow(int row) {
        this.row = row;
    }

    public int getCol() {
        return col;
    }

    public void setCol(int col) {
        this.col = col;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getHintsLeft() {
        return hintsLeft;
    }

    public void setHintsLeft(int hintsLeft) {
        this.hintsLeft = hintsLeft;
    }
}
