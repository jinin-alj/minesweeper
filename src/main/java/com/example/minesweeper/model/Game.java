package com.example.minesweeper.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.LocalDateTime;

@Entity
public class Game {

    public static final char HIDDEN = 'H';
    public static final char FLAGGED = 'F';
    public static final char REVEALED = 'R';
    public static final char EXPLODED = 'X';

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Version
    private Long version;

    @Enumerated(EnumType.STRING)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    private GameStatus status;

    private boolean bot;
    private Long seed;

    @Column(length = 2500)
    private String mineLayout;

    @Column(length = 2500)
    private String cellStates;

    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;

    private int hintsUsed;
    private Integer hintIndex;
    private String hintReason;

    private Integer score;

    protected Game() {
    }

    public Game(Difficulty difficulty, boolean bot, Long seed) {
        this.difficulty = difficulty;
        this.bot = bot;
        this.seed = seed;
        this.status = GameStatus.IN_PROGRESS;
        this.createdAt = LocalDateTime.now();
        this.cellStates = String.valueOf(HIDDEN).repeat(difficulty.getRows() * difficulty.getCols());
    }

    public int getRows() {
        return difficulty.getRows();
    }

    public int getCols() {
        return difficulty.getCols();
    }

    public int getMineCount() {
        return difficulty.getMines();
    }

    public int getCellCount() {
        return getRows() * getCols();
    }

    public char getCellState(int index) {
        return cellStates.charAt(index);
    }

    public void setCellState(int index, char state) {
        char[] states = cellStates.toCharArray();
        states[index] = state;
        cellStates = new String(states);
    }

    public int countCellsInState(char state) {
        int count = 0;
        for (int index = 0; index < cellStates.length(); index++) {
            if (cellStates.charAt(index) == state) {
                count++;
            }
        }
        return count;
    }

    public int getSafeCellsRevealed() {
        return countCellsInState(REVEALED);
    }

    public boolean areMinesPlaced() {
        return mineLayout != null;
    }

    public boolean isMine(int index) {
        return mineLayout.charAt(index) == '1';
    }

    public long getElapsedSeconds() {
        if (startedAt == null) {
            return 0;
        }
        LocalDateTime end = (endedAt != null) ? endedAt : LocalDateTime.now();
        return Duration.between(startedAt, end).getSeconds();
    }

    public boolean hasPendingHint() {
        return hintIndex != null;
    }

    public void setPendingHint(int index, String reason) {
        this.hintIndex = index;
        this.hintReason = reason;
    }

    public void clearPendingHint() {
        this.hintIndex = null;
        this.hintReason = null;
    }

    public void addHintUsed() {
        hintsUsed++;
    }

    public Long getId() {
        return id;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public GameStatus getStatus() {
        return status;
    }

    public void setStatus(GameStatus status) {
        this.status = status;
    }

    public boolean isBot() {
        return bot;
    }

    public Long getSeed() {
        return seed;
    }

    public String getMineLayout() {
        return mineLayout;
    }

    public void setMineLayout(String mineLayout) {
        this.mineLayout = mineLayout;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }

    public int getHintsUsed() {
        return hintsUsed;
    }

    public Integer getHintIndex() {
        return hintIndex;
    }

    public String getHintReason() {
        return hintReason;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }
}
