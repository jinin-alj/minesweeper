package com.example.minesweeper.service;

import com.example.minesweeper.dto.LeaderboardEntryResponse;
import com.example.minesweeper.exception.InvalidRequestException;
import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.model.Game;
import com.example.minesweeper.model.GameStatus;
import com.example.minesweeper.model.Score;
import com.example.minesweeper.repository.ScoreRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScoreService {

    private final ScoreRepository scoreRepository;

    public ScoreService(ScoreRepository scoreRepository) {
        this.scoreRepository = scoreRepository;
    }

    public static int calculateScore(Difficulty difficulty, boolean won,
                                     int safeCellsRevealed, long elapsedSeconds, int hintsUsed) {
        long result = (long) safeCellsRevealed * difficulty.getMultiplier()
                + (won ? 1000L * difficulty.getMultiplier() : 0)
                - 2L * elapsedSeconds
                - 100L * hintsUsed;
        return (int) Math.max(0, result);
    }

    public int recordFinishedGame(Game game) {
        boolean won = game.getStatus() == GameStatus.WON;
        int score = calculateScore(game.getDifficulty(), won,
                game.getSafeCellsRevealed(), game.getElapsedSeconds(), game.getHintsUsed());
        if (!game.isBot()) {
            scoreRepository.save(new Score(
                    game.getId(),
                    game.getDifficulty(),
                    won,
                    score,
                    game.getElapsedSeconds(),
                    game.getHintsUsed(),
                    LocalDateTime.now()));
        }
        return score;
    }

    public List<LeaderboardEntryResponse> getLeaderboard(String difficultyText, int limit) {
        if (limit < 1 || limit > 50) {
            throw new InvalidRequestException("limit must be between 1 and 50");
        }
        List<Score> scores;
        if (difficultyText == null || difficultyText.trim().isEmpty()) {
            scores = scoreRepository.findAllByOrderByScoreDescElapsedSecondsAscFinishedAtAsc();
        } else {
            Difficulty difficulty = Difficulty.fromText(difficultyText);
            scores = scoreRepository.findByDifficultyOrderByScoreDescElapsedSecondsAscFinishedAtAsc(difficulty);
        }
        int resultSize = Math.min(limit, scores.size());
        List<LeaderboardEntryResponse> responses = new ArrayList<>();
        for (int position = 0; position < resultSize; position++) {
            Score score = scores.get(position);
            LeaderboardEntryResponse response = new LeaderboardEntryResponse();
            response.setRank(position + 1);
            response.setScore(score.getScore());
            response.setDifficulty(score.getDifficulty().name());
            response.setWon(score.isWon());
            response.setElapsedSeconds(score.getElapsedSeconds());
            response.setHintsUsed(score.getHintsUsed());
            response.setFinishedAt(score.getFinishedAt());
            response.setGameId(score.getGameId());
            responses.add(response);
        }
        return responses;
    }
}
