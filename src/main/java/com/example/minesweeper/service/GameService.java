package com.example.minesweeper.service;

import com.example.minesweeper.dto.CreateGameRequest;
import com.example.minesweeper.dto.GameResponse;
import com.example.minesweeper.exception.GameNotFoundException;
import com.example.minesweeper.exception.InvalidMoveException;
import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.model.Game;
import com.example.minesweeper.model.GameStatus;
import com.example.minesweeper.repository.GameRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GameService {

    private static final int MAX_GAMES_IN_PROGRESS = 100;
    private static final int MAX_HINTS = 3;

    private final GameRepository gameRepository;

    public GameService(GameRepository gameRepository) {
        this.gameRepository = gameRepository;
    }

    public GameResponse createGame(CreateGameRequest request) {
        Difficulty difficulty = Difficulty.fromText(request.getDifficulty());
        if (gameRepository.countByStatus(GameStatus.IN_PROGRESS) >= MAX_GAMES_IN_PROGRESS) {
            throw new InvalidMoveException("There are already " + MAX_GAMES_IN_PROGRESS
                    + " games in progress. Finish or delete one first.");
        }
        boolean bot = Boolean.TRUE.equals(request.getBot());
        Game game = new Game(difficulty, bot, request.getSeed());
        return toResponse(gameRepository.save(game));
    }

    public GameResponse getGame(Long id) {
        return toResponse(findGame(id));
    }

    public void deleteGame(Long id) {
        if (!gameRepository.existsById(id)) {
            throw new GameNotFoundException(id);
        }
        gameRepository.deleteById(id);
    }

    private Game findGame(Long id) {
        return gameRepository.findById(id).orElseThrow(() -> new GameNotFoundException(id));
    }

    private List<Integer> neighbours(Game game, int index) {
        int row = index / game.getCols();
        int col = index % game.getCols();
        List<Integer> neighbours = new ArrayList<>();
        for (int rowOffset = -1; rowOffset <= 1; rowOffset++) {
            for (int colOffset = -1; colOffset <= 1; colOffset++) {
                int neighbourRow = row + rowOffset;
                int neighbourCol = col + colOffset;
                boolean isTheCellItself = rowOffset == 0 && colOffset == 0;
                boolean isOnTheBoard = neighbourRow >= 0 && neighbourRow < game.getRows()
                        && neighbourCol >= 0 && neighbourCol < game.getCols();
                if (!isTheCellItself && isOnTheBoard) {
                    neighbours.add(neighbourRow * game.getCols() + neighbourCol);
                }
            }
        }
        return neighbours;
    }

    private int countAdjacentMines(Game game, int index) {
        int mines = 0;
        for (int neighbour : neighbours(game, index)) {
            if (game.isMine(neighbour)) {
                mines++;
            }
        }
        return mines;
    }

    private GameResponse toResponse(Game game) {
        GameResponse response = new GameResponse();
        response.setId(game.getId());
        response.setDifficulty(game.getDifficulty().name());
        response.setStatus(game.getStatus().name());
        response.setRows(game.getRows());
        response.setCols(game.getCols());
        response.setMines(game.getMineCount());
        response.setMinesRemaining(minesRemaining(game));
        response.setElapsedSeconds(game.getElapsedSeconds());
        response.setHintsLeft(MAX_HINTS - game.getHintsUsed());
        response.setScore(game.getScore());
        response.setBoard(buildBoard(game));
        return response;
    }

    private int minesRemaining(Game game) {
        if (game.getStatus() == GameStatus.WON) {
            return 0;
        }
        return game.getMineCount() - game.countCellsInState(Game.FLAGGED);
    }

    private List<List<String>> buildBoard(Game game) {
        List<List<String>> board = new ArrayList<>();
        for (int row = 0; row < game.getRows(); row++) {
            List<String> line = new ArrayList<>();
            for (int col = 0; col < game.getCols(); col++) {
                line.add(symbolFor(game, row * game.getCols() + col));
            }
            board.add(line);
        }
        return board;
    }

    private String symbolFor(Game game, int index) {
        char state = game.getCellState(index);
        if (state == Game.REVEALED) {
            return String.valueOf(countAdjacentMines(game, index));
        }
        if (game.getStatus() == GameStatus.IN_PROGRESS) {
            return state == Game.FLAGGED ? "F" : "H";
        }
        if (state == Game.EXPLODED) {
            return "X";
        }
        if (game.getStatus() == GameStatus.WON) {
            return "F";
        }
        if (game.isMine(index)) {
            return state == Game.FLAGGED ? "F" : "*";
        }
        return state == Game.FLAGGED ? "W" : "H";
    }
}
