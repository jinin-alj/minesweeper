package com.example.minesweeper.client;

import com.example.minesweeper.dto.GameResponse;
import com.example.minesweeper.solver.Position;
import com.example.minesweeper.solver.Solver;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class MinesweeperBot {

    private static final String BASE_URL = "http://localhost:8080";

    public static void main(String[] args) {
        String difficulty = args.length > 0 ? args[0] : "BEGINNER";
        int gameCount = parsePositiveArgument(args, 1, "number of games");
        int delay = parseNonNegativeArgument(args, 2, "delay");
        if (gameCount < 0 || delay < 0) {
            return;
        }
        RestClient client = RestClient.create(BASE_URL);
        Solver solver = new Solver();
        int played = 0;
        int won = 0;
        long wonSeconds = 0;
        try {
            for (int gameNumber = 0; gameNumber < gameCount; gameNumber++) {
                GameResponse game = client.post()
                        .uri("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("difficulty", difficulty, "bot", true))
                        .retrieve()
                        .body(GameResponse.class);
                played++;
                System.out.println("Watch it live: " + BASE_URL
                        + "/?game=" + game.getId() + "&watch=1");
                int centreRow = game.getRows() / 2 + 1;
                int centreCol = game.getCols() / 2 + 1;
                game = reveal(client, game, centreRow, centreCol);
                int safetyLimit = game.getRows() * game.getCols() * 2;
                int rounds = 0;
                while ("IN_PROGRESS".equals(game.getStatus()) && rounds < safetyLimit) {
                    rounds++;
                    boolean changed = false;
                    List<Position> mines = solver.findMines(game.getBoard());
                    for (Position mine : mines) {
                        int row = mine.getRow() + 1;
                        int col = mine.getCol() + 1;
                        if (game.getBoard().get(mine.getRow()).get(mine.getCol()).equals("H")) {
                            game = flag(client, game, row, col);
                            changed = true;
                        }
                        if (!"IN_PROGRESS".equals(game.getStatus())) {
                            break;
                        }
                    }
                    if ("IN_PROGRESS".equals(game.getStatus())) {
                        List<Position> safe = solver.findSafeCells(game.getBoard());
                        for (Position position : safe) {
                            int row = position.getRow() + 1;
                            int col = position.getCol() + 1;
                            if (!game.getBoard().get(position.getRow())
                                    .get(position.getCol()).equals("H")) {
                                continue;
                            }
                            game = reveal(client, game, row, col);
                            changed = true;
                            if (!"IN_PROGRESS".equals(game.getStatus())) {
                                break;
                            }
                        }
                    }
                    if ("IN_PROGRESS".equals(game.getStatus()) && !changed) {
                        Position guess = findGuess(game);
                        if (guess != null) {
                            game = reveal(client, game,
                                    guess.getRow() + 1, guess.getCol() + 1);
                        }
                    }
                    if (delay > 0) {
                        Thread.sleep(delay);
                    }
                }
                if ("WON".equals(game.getStatus())) {
                    won++;
                    wonSeconds += game.getElapsedSeconds();
                }
                System.out.println("Game " + game.getId() + ": " + game.getStatus()
                        + ", score " + game.getScore());
            }
            double winRate = played == 0 ? 0 : won * 100.0 / played;
            long averageWonTime = won == 0 ? 0 : wonSeconds / won;
            System.out.printf("Games won / played: %d / %d%n", won, played);
            System.out.printf("Win rate: %.2f%%%n", winRate);
            System.out.println("Average time of won games: " + averageWonTime + " seconds");
        } catch (RestClientResponseException exception) {
            System.out.println("Server said " + exception.getStatusCode().value()
                    + ": " + exception.getResponseBodyAsString());
        } catch (ResourceAccessException exception) {
            System.out.println("Can't reach " + BASE_URL
                    + ". Start MinesweeperApplication first.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            System.out.println("Bot stopped.");
        }
    }

    private static GameResponse reveal(RestClient client, GameResponse game,
                                       int row, int col) {
        return client.post()
                .uri("/api/games/{id}/cells/{row}/{col}/reveal",
                        game.getId(), row, col)
                .retrieve()
                .body(GameResponse.class);
    }

    private static GameResponse flag(RestClient client, GameResponse game,
                                     int row, int col) {
        return client.put()
                .uri("/api/games/{id}/cells/{row}/{col}/flag",
                        game.getId(), row, col)
                .retrieve()
                .body(GameResponse.class);
    }

    private static Position findGuess(GameResponse game) {
        List<Position> hidden = new ArrayList<>();
        for (int row = 0; row < game.getRows(); row++) {
            for (int col = 0; col < game.getCols(); col++) {
                if ("H".equals(game.getBoard().get(row).get(col))) {
                    hidden.add(new Position(row, col));
                }
            }
        }
        if (hidden.isEmpty()) {
            return null;
        }
        return hidden.get(new Random().nextInt(hidden.size()));
    }

    private static int parsePositiveArgument(String[] args, int index, String name) {
        if (args.length <= index) {
            return index == 1 ? 1 : 0;
        }
        try {
            int value = Integer.parseInt(args[index]);
            if (value <= 0) {
                printUsage(name);
                return -1;
            }
            return value;
        } catch (NumberFormatException exception) {
            printUsage(name);
            return -1;
        }
    }

    private static int parseNonNegativeArgument(String[] args, int index, String name) {
        if (args.length <= index) {
            return 0;
        }
        try {
            int value = Integer.parseInt(args[index]);
            if (value < 0) {
                printUsage(name);
                return -1;
            }
            return value;
        } catch (NumberFormatException exception) {
            printUsage(name);
            return -1;
        }
    }

    private static void printUsage(String name) {
        System.out.println("Usage: MinesweeperBot [difficulty] [games > 0] [delay >= 0]");
        System.out.println("Invalid " + name + ".");
    }
}
