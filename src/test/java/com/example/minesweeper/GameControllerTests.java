package com.example.minesweeper;

import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.model.Game;
import com.example.minesweeper.repository.GameRepository;
import com.example.minesweeper.repository.ScoreRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GameControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private ScoreRepository scoreRepository;

    @BeforeEach
    void startWithAnEmptyDatabase() {
        gameRepository.deleteAll();
        scoreRepository.deleteAll();
    }

    @Test
    void createsEveryDifficultyWithAHiddenBoard() throws Exception {
        for (Difficulty difficulty : Difficulty.values()) {
            String json = createRequest("{\"difficulty\":\"" + difficulty.name() + "\"}")
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                    .andExpect(jsonPath("$.rows").value(difficulty.getRows()))
                    .andExpect(jsonPath("$.cols").value(difficulty.getCols()))
                    .andExpect(jsonPath("$.mines").value(difficulty.getMines()))
                    .andExpect(jsonPath("$.minesRemaining").value(difficulty.getMines()))
                    .andExpect(jsonPath("$.hintsLeft").value(3))
                    .andExpect(jsonPath("$.elapsedSeconds").value(0))
                    .andExpect(jsonPath("$.score").isEmpty())
                    .andReturn().getResponse().getContentAsString();
            List<List<String>> board = JsonPath.read(json, "$.board");
            assertEquals(difficulty.getRows(), board.size());
            for (List<String> row : board) {
                assertEquals(difficulty.getCols(), row.size());
                assertTrue(row.stream().allMatch(symbol -> symbol.equals("H")));
            }
        }
    }

    @Test
    void acceptsDifficultyInAnyCaseWithSpaces() throws Exception {
        createRequest("{\"difficulty\":\" beginner \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.difficulty").value("BEGINNER"));
    }

    @Test
    void rejectsInvalidDifficulties() throws Exception {
        createRequest("{\"difficulty\":\"EXPRT\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "difficulty must be one of: BEGINNER, INTERMEDIATE, ADVANCED, EXPERT, IMPOSSIBLE"));
        createRequest("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("difficulty is required"));
        createRequest("{\"difficulty\":\"   \"}").andExpect(status().isBadRequest());
        createRequest("{\"difficulty\":3}").andExpect(status().isBadRequest());
        createRequest("{\"difficulty\":\"EXPERT\",\"rows\":100}").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTheHundredAndFirstGameInProgress() throws Exception {
        for (int game = 0; game < 100; game++) {
            createRequest("{\"difficulty\":\"BEGINNER\"}").andExpect(status().isCreated());
        }
        createRequest("{\"difficulty\":\"BEGINNER\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "There are already 100 games in progress. Finish or delete one first."));
    }

    @Test
    void unknownGamesAreNotFoundAndMalformedIdsAreBadRequests() throws Exception {
        mockMvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Game 999 does not exist"));
        mockMvc.perform(get("/api/games/-5")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/games/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/games/1.5")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/games/99999999999999999999")).andExpect(status().isBadRequest());
    }

    @Test
    void deletingAGameRemovesIt() throws Exception {
        long id = createGame("BEGINNER", 1);
        mockMvc.perform(delete("/api/games/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/games/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void coordinatesOutsideTheBoardAreBadRequests() throws Exception {
        long id = createGame("BEGINNER", 1);
        reveal(id, 0, 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("row must be between 1 and 10"));
        reveal(id, 11, 1).andExpect(status().isBadRequest());
        reveal(id, -1, 1).andExpect(status().isBadRequest());
        reveal(id, 1, 11).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("col must be between 1 and 10"));
        mockMvc.perform(post("/api/games/" + id + "/cells/abc/1/reveal")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/games/" + id + "/cells/1.5/1/reveal")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/games/" + id + "/cells/1/1/reveal")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void theFirstClickAndItsNeighboursAreNeverMines() throws Exception {
        int[][] firstClicks = {{5, 5}, {1, 1}, {10, 10}};
        for (long seed = 1; seed <= 50; seed++) {
            for (int[] click : firstClicks) {
                long id = createGame("BEGINNER", seed);
                reveal(id, click[0], click[1]).andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
                Game game = savedGame(id);
                assertEquals(20, game.getMineLayout().chars().filter(cell -> cell == '1').count());
                for (int row = click[0] - 2; row <= click[0]; row++) {
                    for (int col = click[1] - 2; col <= click[1]; col++) {
                        if (row >= 0 && row < 10 && col >= 0 && col < 10) {
                            assertFalse(game.isMine(row * 10 + col));
                        }
                    }
                }
                gameRepository.deleteById(id);
            }
        }
    }

    @Test
    void theSameSeedAndFirstClickGiveTheSameMines() throws Exception {
        long first = createGame("EXPERT", 77);
        long second = createGame("EXPERT", 77);
        reveal(first, 20, 20);
        reveal(second, 20, 20);
        assertEquals(savedGame(first).getMineLayout(), savedGame(second).getMineLayout());
    }

    @Test
    void floodFillLeavesNoZeroNextToAHiddenCellOnTheBiggestBoard() throws Exception {
        long id = createGame("IMPOSSIBLE", 5);
        String json = reveal(id, 25, 25).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<List<String>> board = JsonPath.read(json, "$.board");
        for (int row = 0; row < 50; row++) {
            for (int col = 0; col < 50; col++) {
                if (board.get(row).get(col).equals("0")) {
                    for (int neighbourRow = row - 1; neighbourRow <= row + 1; neighbourRow++) {
                        for (int neighbourCol = col - 1; neighbourCol <= col + 1; neighbourCol++) {
                            if (neighbourRow >= 0 && neighbourRow < 50 && neighbourCol >= 0 && neighbourCol < 50) {
                                assertNotEquals("H", board.get(neighbourRow).get(neighbourCol));
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void revealingAFlaggedOrRevealedCellIsAConflict() throws Exception {
        long id = createGame("BEGINNER", 1);
        flag(id, 1, 1);
        reveal(id, 1, 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This cell is flagged. Remove the flag first."));
        reveal(id, 5, 5);
        reveal(id, 5, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This cell is already revealed"));
    }

    @Test
    void revealingAMineLosesAndShowsTheBoard() throws Exception {
        long id = savedGame(
                "RRHMH",
                "HWHHH");
        reveal(id, 1, 4).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"))
                .andExpect(jsonPath("$.score").isNumber())
                .andExpect(jsonPath("$.board[0][3]").value("X"))
                .andExpect(jsonPath("$.board[1][1]").value("W"))
                .andExpect(jsonPath("$.board[9][9]").value("*"));
        assertNotNull(savedGame(id).getEndedAt());
        reveal(id, 3, 3).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This game is already over (LOST)"));
    }

    @Test
    void revealingEverySafeCellWins() throws Exception {
        long id = createGame("BEGINNER", 3);
        reveal(id, 5, 5);
        String json = "";
        for (int index = 0; index < 100; index++) {
            Game game = savedGame(id);
            if (!game.isMine(index) && game.getCellState(index) == Game.HIDDEN) {
                json = reveal(id, index / 10 + 1, index % 10 + 1)
                        .andReturn().getResponse().getContentAsString();
            }
        }
        assertEquals("WON", JsonPath.read(json, "$.status"));
        assertEquals(0, (int) JsonPath.read(json, "$.minesRemaining"));
        assertFalse(json.contains("\"H\"") || json.contains("\"*\""));
        assertNotNull(JsonPath.read(json, "$.score"));
        assertEquals(1, scoreRepository.count());
        flag(id, 1, 1).andExpect(status().isConflict());
    }

    @Test
    void placingAFlagTwiceCountsOnceAndRemovingIsIdempotent() throws Exception {
        long id = createGame("BEGINNER", 1);
        flag(id, 1, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.board[0][0]").value("F"))
                .andExpect(jsonPath("$.minesRemaining").value(19))
                .andExpect(jsonPath("$.elapsedSeconds").value(0));
        flag(id, 1, 1).andExpect(status().isOk()).andExpect(jsonPath("$.minesRemaining").value(19));
        unflag(id, 1, 1).andExpect(status().isOk()).andExpect(jsonPath("$.minesRemaining").value(20));
        unflag(id, 1, 1).andExpect(status().isOk()).andExpect(jsonPath("$.board[0][0]").value("H"));
        assertNull(savedGame(id).getStartedAt());
    }

    @Test
    void flaggingARevealedCellIsAConflict() throws Exception {
        long id = createGame("BEGINNER", 1);
        reveal(id, 5, 5);
        flag(id, 5, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can't flag a revealed cell"));
    }

    @Test
    void moreFlagsThanMinesGiveANegativeCount() throws Exception {
        long id = createGame("BEGINNER", 1);
        for (int col = 1; col <= 10; col++) {
            flag(id, 1, col);
            flag(id, 2, col);
            flag(id, 3, col);
        }
        mockMvc.perform(get("/api/games/" + id)).andExpect(jsonPath("$.minesRemaining").value(-10));
    }

    @Test
    void theTimerStartsAtTheFirstRevealAndStopsAtTheEnd() throws Exception {
        long id = savedGame("RRHMH");
        Game game = savedGame(id);
        game.setStartedAt(LocalDateTime.now().minusSeconds(30));
        gameRepository.save(game);
        reveal(id, 1, 4).andExpect(jsonPath("$.elapsedSeconds").value(30));
        long endedAfter = savedGame(id).getElapsedSeconds();
        assertEquals(endedAfter, savedGame(id).getElapsedSeconds());

        long fresh = createGame("BEGINNER", 1);
        assertNull(savedGame(fresh).getStartedAt());
        reveal(fresh, 5, 5);
        assertNotNull(savedGame(fresh).getStartedAt());
    }

    @Test
    void chordOpensTheNeighboursWhenTheFlagsMatch() throws Exception {
        long id = savedGame(
                "HRFH",
                "HHHH");
        chord(id, 1, 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.board[0][0]").value("0"))
                .andExpect(jsonPath("$.board[1][1]").value("1"));
    }

    @Test
    void chordWithAWrongFlagExplodesTheRealMine() throws Exception {
        long id = savedGame(
                "HRMH",
                "HHWH");
        chord(id, 1, 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"))
                .andExpect(jsonPath("$.board[0][2]").value("X"))
                .andExpect(jsonPath("$.board[1][2]").value("W"));
    }

    @Test
    void chordIsRejectedWhenItCannotBeDone() throws Exception {
        long id = savedGame(
                "RRMM",
                "HHFH");
        chord(id, 1, 2).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This 2 has 1 flags around it"));
        chord(id, 1, 1).andExpect(status().isConflict());
        chord(id, 5, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can only chord a revealed number"));
        chord(id, 2, 3).andExpect(status().isConflict());

        long zero = savedGame("RHHM");
        chord(zero, 1, 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("There is nothing to chord around a 0"));
    }

    @Test
    void hintsNeedAStartedGameAndRunOutAfterThree() throws Exception {
        long id = createGame("BEGINNER", 4);
        hint(id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your first click is always safe, click anywhere"));
        reveal(id, 5, 5);
        for (int hintsLeft = 2; hintsLeft >= 0; hintsLeft--) {
            String json = hint(id).andExpect(status().isOk())
                    .andExpect(jsonPath("$.hintsLeft").value(hintsLeft))
                    .andReturn().getResponse().getContentAsString();
            hint(id).andExpect(jsonPath("$.hintsLeft").value(hintsLeft));
            reveal(id, JsonPath.read(json, "$.row"), JsonPath.read(json, "$.col"));
        }
        hint(id).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("No hints left"));
    }

    @Test
    void theLastPendingHintIsRepeatedForFree() throws Exception {
        long id = createGame("INTERMEDIATE", 4);
        reveal(id, 10, 10);
        for (int hint = 0; hint < 2; hint++) {
            String json = hint(id).andReturn().getResponse().getContentAsString();
            reveal(id, JsonPath.read(json, "$.row"), JsonPath.read(json, "$.col"));
        }
        String third = hint(id).andExpect(jsonPath("$.hintsLeft").value(0))
                .andReturn().getResponse().getContentAsString();
        assertEquals(third, hint(id).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void hintsNeverPointAtAMine() throws Exception {
        for (long seed = 1; seed <= 30; seed++) {
            long id = createGame("EXPERT", seed);
            reveal(id, 20, 20);
            String json = hint(id).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            int row = JsonPath.read(json, "$.row");
            int col = JsonPath.read(json, "$.col");
            assertFalse(savedGame(id).isMine((row - 1) * 40 + (col - 1)));
        }
    }

    @Test
    void aWrongFlagCannotTrickTheHintIntoAMine() throws Exception {
        long id = savedGame(
                "RRMH",
                "WHHH");
        String json = hint(id).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int row = JsonPath.read(json, "$.row");
        int col = JsonPath.read(json, "$.col");
        assertFalse(savedGame(id).isMine((row - 1) * 10 + (col - 1)));
    }

    @Test
    void theHintPointsAtAWrongFlagWhenThatIsTheOnlySafeCellLeft() throws Exception {
        Game game = new Game(Difficulty.BEGINNER, false, null);
        game.setMineLayout("0".repeat(80) + "1".repeat(20));
        game.setStartedAt(LocalDateTime.now());
        for (int index = 0; index < 79; index++) {
            game.setCellState(index, Game.REVEALED);
        }
        game.setCellState(79, Game.FLAGGED);
        long id = gameRepository.save(game).getId();
        hint(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("WRONG_FLAG"))
                .andExpect(jsonPath("$.row").value(8))
                .andExpect(jsonPath("$.col").value(10));
    }

    @Test
    void botGamesGetAScoreButStayOffTheLeaderboard() throws Exception {
        long id = savedGame("RRHMH");
        Game game = savedGame(id);
        Game botGame = new Game(Difficulty.BEGINNER, true, null);
        botGame.setMineLayout(game.getMineLayout());
        botGame.setStartedAt(LocalDateTime.now());
        long botId = gameRepository.save(botGame).getId();
        reveal(botId, 1, 4).andExpect(jsonPath("$.status").value("LOST"))
                .andExpect(jsonPath("$.score").isNumber());
        assertEquals(0, scoreRepository.count());
        reveal(id, 1, 4);
        assertEquals(1, scoreRepository.count());
    }

    private ResultActions createRequest(String body) throws Exception {
        return mockMvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createGame(String difficulty, long seed) throws Exception {
        String json = createRequest("{\"difficulty\":\"" + difficulty + "\",\"seed\":" + seed + "}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(json, "$.id");
        return id.longValue();
    }

    private long savedGame(String... topRows) {
        Game game = new Game(Difficulty.BEGINNER, false, null);
        char[] mines = "0".repeat(100).toCharArray();
        int mineCount = 0;
        for (int row = 0; row < topRows.length; row++) {
            for (int col = 0; col < topRows[row].length(); col++) {
                int index = row * 10 + col;
                char cell = topRows[row].charAt(col);
                if (cell == 'M' || cell == 'F') {
                    mines[index] = '1';
                    mineCount++;
                }
                if (cell == 'R') {
                    game.setCellState(index, Game.REVEALED);
                }
                if (cell == 'F' || cell == 'W') {
                    game.setCellState(index, Game.FLAGGED);
                }
            }
        }
        for (int index = 99; mineCount < 20; index--) {
            mines[index] = '1';
            mineCount++;
        }
        game.setMineLayout(new String(mines));
        game.setStartedAt(LocalDateTime.now());
        return gameRepository.save(game).getId();
    }

    private Game savedGame(long id) {
        return gameRepository.findById(id).orElseThrow();
    }

    private ResultActions reveal(long id, int row, int col) throws Exception {
        return mockMvc.perform(post("/api/games/" + id + "/cells/" + row + "/" + col + "/reveal"));
    }

    private ResultActions flag(long id, int row, int col) throws Exception {
        return mockMvc.perform(put("/api/games/" + id + "/cells/" + row + "/" + col + "/flag"));
    }

    private ResultActions unflag(long id, int row, int col) throws Exception {
        return mockMvc.perform(delete("/api/games/" + id + "/cells/" + row + "/" + col + "/flag"));
    }

    private ResultActions chord(long id, int row, int col) throws Exception {
        return mockMvc.perform(post("/api/games/" + id + "/cells/" + row + "/" + col + "/chord"));
    }

    private ResultActions hint(long id) throws Exception {
        return mockMvc.perform(post("/api/games/" + id + "/hint"));
    }
}
