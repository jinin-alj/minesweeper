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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Service
public class GameService {

    private static final int MAX_GAMES_IN_PROGRESS = 100;
    private static final int MAX_HINTS = 3;

    private final GameRepository gameRepository;
    private final ScoreService scoreService;
    private final Solver solver;

    public GameService(GameRepository gameRepository, ScoreService scoreService, Solver solver) {
        this.gameRepository = gameRepository;
        this.scoreService = scoreService;
        this.solver = solver;
    }

    @Transactional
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

    @Transactional
    public void deleteGame(Long id) {
        Game game = findGame(id);
        gameRepository.delete(game);
    }

    @Transactional
    public GameResponse reveal(Long id, int row, int col) {
        Game game = findGame(id);
        int index = validateCell(game, row, col);
        validateInProgress(game);
        if (game.getCellState(index) == Game.FLAGGED) {
            throw new InvalidMoveException("Remove the flag first");
        }
        if (game.getCellState(index) == Game.REVEALED) {
            throw new InvalidMoveException("This cell is already revealed");
        }
        if (!game.areMinesPlaced()) {
            placeMines(game, index);
            game.setStartedAt(LocalDateTime.now());
        }
        clearPendingHint(game);
        if (game.isMine(index)) {
            loseGame(game, index);
        } else {
            revealSafeArea(game, index);
            checkWin(game);
        }
        return toResponse(gameRepository.save(game));
    }

    @Transactional
    public GameResponse flag(Long id, int row, int col) {
        Game game = findGame(id);
        int index = validateCell(game, row, col);
        validateInProgress(game);
        char state = game.getCellState(index);
        if (state == Game.REVEALED) {
            throw new InvalidMoveException("This cell is already revealed");
        }
        if (state == Game.HIDDEN) {
            game.setCellState(index, Game.FLAGGED);
        }
        clearPendingHint(game);
        return toResponse(gameRepository.save(game));
    }

    @Transactional
    public GameResponse unflag(Long id, int row, int col) {
        Game game = findGame(id);
        int index = validateCell(game, row, col);
        validateInProgress(game);
        if (game.getCellState(index) == Game.FLAGGED) {
            game.setCellState(index, Game.HIDDEN);
        }
        clearPendingHint(game);
        return toResponse(gameRepository.save(game));
    }

    @Transactional
    public GameResponse chord(Long id, int row, int col) {
        Game game = findGame(id);
        int index = validateCell(game, row, col);
        validateInProgress(game);
        char state = game.getCellState(index);
        if (state != Game.REVEALED) {
            throw new InvalidMoveException("Only a revealed number can be chorded");
        }
        int number = countAdjacentMines(game, index);
        if (number == 0) {
            throw new InvalidMoveException("This 0 cannot be chorded");
        }
        int flags = 0;
        List<Integer> hiddenNeighbours = new ArrayList<>();
        for (int neighbour : neighbours(game, index)) {
            char neighbourState = game.getCellState(neighbour);
            if (neighbourState == Game.FLAGGED) {
                flags++;
            } else if (neighbourState == Game.HIDDEN) {
                hiddenNeighbours.add(neighbour);
            }
        }
        if (flags != number) {
            throw new InvalidMoveException("This " + number + " has " + flags
                    + " flags around it");
        }
        clearPendingHint(game);
        for (int neighbour : hiddenNeighbours) {
            if (game.isMine(neighbour)) {
                loseGame(game, neighbour);
                break;
            }
            revealSafeArea(game, neighbour);
        }
        checkWin(game);
        return toResponse(gameRepository.save(game));
    }

    @Transactional
    public HintResponse hint(Long id) {
        Game game = findGame(id);
        validateInProgress(game);
        if (!game.areMinesPlaced()) {
            throw new InvalidMoveException("your first click is always safe, click anywhere");
        }
        if (game.getHintsUsed() >= MAX_HINTS) {
            throw new InvalidMoveException("No hints left");
        }
        if (game.hasPendingHint()) {
            int index = game.getHintIndex();
            return new HintResponse(index / game.getCols() + 1,
                    index % game.getCols() + 1,
                    game.getHintReason(),
                    MAX_HINTS - game.getHintsUsed());
        }
        Position position = findHintPosition(game);
        int index = position.getRow() * game.getCols() + position.getCol();
        game.addHintUsed();
        game.setPendingHint(index, hintReason(game, position));
        gameRepository.save(game);
        return new HintResponse(position.getRow() + 1, position.getCol() + 1,
                game.getHintReason(), MAX_HINTS - game.getHintsUsed());
    }

    private Position findHintPosition(Game game) {
        List<Position> safe = solver.findSafeCells(buildBoard(game));
        for (Position position : safe) {
            int index = position.getRow() * game.getCols() + position.getCol();
            if (game.getCellState(index) == Game.HIDDEN) {
                return position;
            }
        }
        List<Position> luckyPositions = new ArrayList<>();
        for (int index = 0; index < game.getCellCount(); index++) {
            if (game.getCellState(index) == Game.HIDDEN && !game.isMine(index)) {
                luckyPositions.add(new Position(index / game.getCols(),
                        index % game.getCols()));
            }
        }
        if (!luckyPositions.isEmpty()) {
            Random random = game.getSeed() == null
                    ? new Random()
                    : new Random(game.getSeed());
            return luckyPositions.get(random.nextInt(luckyPositions.size()));
        }
        List<Position> wrongFlagPositions = new ArrayList<>();
        for (int index = 0; index < game.getCellCount(); index++) {
            if (game.getCellState(index) == Game.FLAGGED && !game.isMine(index)) {
                wrongFlagPositions.add(new Position(index / game.getCols(),
                        index % game.getCols()));
            }
        }
        if (!wrongFlagPositions.isEmpty()) {
            return wrongFlagPositions.get(0);
        }
        throw new InvalidMoveException("No safe cell is available");
    }

    private String hintReason(Game game, Position position) {
        for (Position safe : solver.findSafeCells(buildBoard(game))) {
            if (safe.equals(position)) {
                int index = position.getRow() * game.getCols() + position.getCol();
                if (game.getCellState(index) == Game.HIDDEN) {
                    return "DEDUCED";
                }
            }
        }
        int index = position.getRow() * game.getCols() + position.getCol();
        if (game.getCellState(index) == Game.FLAGGED) {
            return "WRONG_FLAG";
        }
        return "LUCKY";
    }

    private Game findGame(Long id) {
        return gameRepository.findById(id)
                .orElseThrow(() -> new GameNotFoundException(id));
    }

    private int validateCell(Game game, int row, int col) {
        if (row < 1 || row > game.getRows()) {
            throw new InvalidRequestException("row must be between 1 and " + game.getRows());
        }
        if (col < 1 || col > game.getCols()) {
            throw new InvalidRequestException("col must be between 1 and " + game.getCols());
        }
        return (row - 1) * game.getCols() + col - 1;
    }

    private void validateInProgress(Game game) {
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new InvalidMoveException("The game is already over");
        }
    }

    private void placeMines(Game game, int firstIndex) {
        Random random = game.getSeed() == null
                ? new Random()
                : new Random(game.getSeed());
        List<Integer> candidates = new ArrayList<>();
        for (int index = 0; index < game.getCellCount(); index++) {
            if (!neighbours(game, firstIndex).contains(index) && index != firstIndex) {
                candidates.add(index);
            }
        }
        char[] layout = new char[game.getCellCount()];
        for (int index = 0; index < layout.length; index++) {
            layout[index] = '0';
        }
        for (int mine = 0; mine < game.getMineCount(); mine++) {
            int position = random.nextInt(candidates.size());
            layout[candidates.remove(position)] = '1';
        }
        game.setMineLayout(new String(layout));
    }

    private void revealSafeArea(Game game, int startIndex) {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(startIndex);
        while (!queue.isEmpty()) {
            int index = queue.remove();
            if (game.getCellState(index) != Game.HIDDEN) {
                continue;
            }
            game.setCellState(index, Game.REVEALED);
            if (countAdjacentMines(game, index) == 0) {
                for (int neighbour : neighbours(game, index)) {
                    if (game.getCellState(neighbour) == Game.HIDDEN
                            && !game.isMine(neighbour)) {
                        queue.add(neighbour);
                    }
                }
            }
        }
    }

    private void checkWin(Game game) {
        for (int index = 0; index < game.getCellCount(); index++) {
            if (!game.isMine(index) && game.getCellState(index) != Game.REVEALED) {
                return;
            }
        }
        finishGame(game, GameStatus.WON);
    }

    private void loseGame(Game game, int explodedIndex) {
        game.setCellState(explodedIndex, Game.EXPLODED);
        finishGame(game, GameStatus.LOST);
    }

    private void finishGame(Game game, GameStatus status) {
        game.setStatus(status);
        game.setEndedAt(LocalDateTime.now());
        int score = scoreService.recordFinishedGame(game);
        game.setScore(score);
    }

    private void clearPendingHint(Game game) {
        game.clearPendingHint();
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
