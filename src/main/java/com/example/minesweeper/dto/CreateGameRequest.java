package com.example.minesweeper.dto;

import jakarta.validation.constraints.NotBlank;

public class CreateGameRequest {

    @NotBlank(message = "difficulty is required")
    private String difficulty;

    private Boolean bot;

    private Long seed;

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public Boolean getBot() {
        return bot;
    }

    public void setBot(Boolean bot) {
        this.bot = bot;
    }

    public Long getSeed() {
        return seed;
    }

    public void setSeed(Long seed) {
        this.seed = seed;
    }
}
