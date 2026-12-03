package com.example.minesweeper.service;

import com.example.minesweeper.dto.CreateGameRequest;
import com.example.minesweeper.dto.GameResponse;
import com.example.minesweeper.dto.HintResponse;
import com.example.minesweeper.exception.GameNotFoundException;
import com.example.minesweeper.exception.InvalidMoveException;
import com.example.minesweeper.exception.InvalidRequestException;
import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.model.Game;
import com.example.minesweeper.model.GameStatus;
import com.example.minesweeper.repository.GameRepository;
import com.example.minesweeper.solver.Position;
import com.example.minesweeper.solver.Solver;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

@Service
public class GameService {

    private static final int MAX_GAMES_IN_PROGRESS = 100;
    private static final int MAX_HINTS = 3;

    private final GameRepository gameRepository;
    private final Solver solver;
    private final ScoreService scoreService;

    public GameService(GameRepository gameRepository, Solver solver, ScoreService scoreService) {
        this.gameRepository = gameRepository;
        this.solver = solver;
        this.scoreService = scoreService;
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

    public GameResponse reveal(Long id, int row, int col) {
        Game game = findGame(id);
        int index = toIndex(game, row, col);
        checkInProgress(game);
        if (game.getCellState(index) == Game.FLAGGED) {
            throw new InvalidMoveException("This cell is flagged. Remove the flag first.");
        }
        if (game.getCellState(index) == Game.REVEALED) {
            throw new InvalidMoveException("This cell is already revealed");
        }
        if (!game.areMinesPlaced()) {
            placeMines(game, index);
            game.setStartedAt(LocalDateTime.now());
        }
        if (game.isMine(index)) {
            game.setCellState(index, Game.EXPLODED);
            finishGame(game, GameStatus.LOST);
        } else {
            openCells(game, index);
            checkWin(game);
        }
        game.clearPendingHint();
        return toResponse(gameRepository.save(game));
    }

    public GameResponse placeFlag(Long id, int row, int col) {
        Game game = findGame(id);
        int index = toIndex(game, row, col);
        checkInProgress(game);
        if (game.getCellState(index) == Game.REVEALED) {
            throw new InvalidMoveException("You can't flag a revealed cell");
        }
        game.setCellState(index, Game.FLAGGED);
        game.clearPendingHint();
        return toResponse(gameRepository.save(game));
    }

    public GameResponse removeFlag(Long id, int row, int col) {
        Game game = findGame(id);
        int index = toIndex(game, row, col);
        checkInProgress(game);
        if (game.getCellState(index) == Game.FLAGGED) {
            game.setCellState(index, Game.HIDDEN);
        }
        game.clearPendingHint();
        return toResponse(gameRepository.save(game));
    }

    public GameResponse chord(Long id, int row, int col) {
        Game game = findGame(id);
        int index = toIndex(game, row, col);
        checkInProgress(game);
        if (game.getCellState(index) != Game.REVEALED) {
            throw new InvalidMoveException("You can only chord a revealed number");
        }
        int minesAround = countAdjacentMines(game, index);
        if (minesAround == 0) {
            throw new InvalidMoveException("There is nothing to chord around a 0");
        }
        List<Integer> neighbours = neighbours(game, index);
        int flagsAround = 0;
        for (int neighbour : neighbours) {
            if (game.getCellState(neighbour) == Game.FLAGGED) {
                flagsAround++;
            }
        }
        if (flagsAround != minesAround) {
            throw new InvalidMoveException("This " + minesAround + " has " + flagsAround + " flags around it");
        }
        boolean exploded = false;
        for (int neighbour : neighbours) {
            if (game.getCellState(neighbour) != Game.HIDDEN) {
                continue;
            }
            if (game.isMine(neighbour)) {
                game.setCellState(neighbour, Game.EXPLODED);
                exploded = true;
            } else {
                openCells(game, neighbour);
            }
        }
        if (exploded) {
            finishGame(game, GameStatus.LOST);
        } else {
            checkWin(game);
        }
        game.clearPendingHint();
        return toResponse(gameRepository.save(game));
    }

    public HintResponse hint(Long id) {
        Game game = findGame(id);
        checkInProgress(game);
        if (!game.areMinesPlaced()) {
            throw new InvalidMoveException("Your first click is always safe, click anywhere");
        }
        if (!game.hasPendingHint()) {
            if (game.getHintsUsed() >= MAX_HINTS) {
                throw new InvalidMoveException("No hints left");
            }
            chooseHint(game);
            game.addHintUsed();
            gameRepository.save(game);
        }
        return toHintResponse(game);
    }

    private Game findGame(Long id) {
        return gameRepository.findById(id).orElseThrow(() -> new GameNotFoundException(id));
    }

    private int toIndex(Game game, int row, int col) {
        if (row < 1 || row > game.getRows()) {
            throw new InvalidRequestException("row must be between 1 and " + game.getRows());
        }
        if (col < 1 || col > game.getCols()) {
            throw new InvalidRequestException("col must be between 1 and " + game.getCols());
        }
        return (row - 1) * game.getCols() + (col - 1);
    }

    private void checkInProgress(Game game) {
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new InvalidMoveException("This game is already over (" + game.getStatus() + ")");
        }
    }

    private void placeMines(Game game, int firstClickIndex) {
        List<Integer> safeZone = neighbours(game, firstClickIndex);
        safeZone.add(firstClickIndex);
        List<Integer> candidates = new ArrayList<>();
        for (int index = 0; index < game.getCellCount(); index++) {
            if (!safeZone.contains(index)) {
                candidates.add(index);
            }
        }
        Random random = (game.getSeed() == null) ? new Random() : new Random(game.getSeed());
        Collections.shuffle(candidates, random);
        char[] layout = "0".repeat(game.getCellCount()).toCharArray();
        for (int mine = 0; mine < game.getMineCount(); mine++) {
            layout[candidates.get(mine)] = '1';
        }
        game.setMineLayout(new String(layout));
    }

    private void openCells(Game game, int startIndex) {
        List<Integer> cellsToOpen = new ArrayList<>();
        cellsToOpen.add(startIndex);
        while (!cellsToOpen.isEmpty()) {
            int index = cellsToOpen.remove(cellsToOpen.size() - 1);
            if (game.getCellState(index) != Game.HIDDEN) {
                continue;
            }
            game.setCellState(index, Game.REVEALED);
            if (countAdjacentMines(game, index) == 0) {
                for (int neighbour : neighbours(game, index)) {
                    if (game.getCellState(neighbour) == Game.HIDDEN) {
                        cellsToOpen.add(neighbour);
                    }
                }
            }
        }
    }

    private void chooseHint(Game game) {
        for (Position position : solver.findSafeCells(buildBoard(game))) {
            int index = position.getRow() * game.getCols() + position.getCol();
            if (game.getCellState(index) == Game.HIDDEN && !game.isMine(index)) {
                game.setPendingHint(index, "DEDUCED");
                return;
            }
        }
        List<Integer> hiddenSafeCells = new ArrayList<>();
        List<Integer> wronglyFlaggedCells = new ArrayList<>();
        for (int index = 0; index < game.getCellCount(); index++) {
            if (game.isMine(index)) {
                continue;
            }
            if (game.getCellState(index) == Game.HIDDEN) {
                hiddenSafeCells.add(index);
            } else if (game.getCellState(index) == Game.FLAGGED) {
                wronglyFlaggedCells.add(index);
            }
        }
        if (!hiddenSafeCells.isEmpty()) {
            int randomCell = hiddenSafeCells.get(new Random().nextInt(hiddenSafeCells.size()));
            game.setPendingHint(randomCell, "LUCKY");
        } else {
            game.setPendingHint(wronglyFlaggedCells.get(0), "WRONG_FLAG");
        }
    }

    private HintResponse toHintResponse(Game game) {
        int index = game.getHintIndex();
        HintResponse response = new HintResponse();
        response.setRow(index / game.getCols() + 1);
        response.setCol(index % game.getCols() + 1);
        response.setReason(game.getHintReason());
        response.setHintsLeft(MAX_HINTS - game.getHintsUsed());
        return response;
    }

    private void checkWin(Game game) {
        if (game.getSafeCellsRevealed() == game.getCellCount() - game.getMineCount()) {
            finishGame(game, GameStatus.WON);
        }
    }

    private void finishGame(Game game, GameStatus result) {
        game.setStatus(result);
        game.setEndedAt(LocalDateTime.now());
        game.setScore(scoreService.recordFinishedGame(game));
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
