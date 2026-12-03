package com.example.minesweeper.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.LocalDateTime;

@Entity
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private Long gameId;

    @Enumerated(EnumType.STRING)
    private Difficulty difficulty;

    private boolean won;
    private int score;
    private long elapsedSeconds;
    private int hintsUsed;
    private LocalDateTime finishedAt;

    protected Score() {
    }

    public Score(Long gameId, Difficulty difficulty, boolean won, int score,
                 long elapsedSeconds, int hintsUsed, LocalDateTime finishedAt) {
        this.gameId = gameId;
        this.difficulty = difficulty;
        this.won = won;
        this.score = score;
        this.elapsedSeconds = elapsedSeconds;
        this.hintsUsed = hintsUsed;
        this.finishedAt = finishedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getGameId() {
        return gameId;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public boolean isWon() {
        return won;
    }

    public int getScore() {
        return score;
    }

    public long getElapsedSeconds() {
        return elapsedSeconds;
    }

    public int getHintsUsed() {
        return hintsUsed;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }
}
