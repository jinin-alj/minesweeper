package com.example.minesweeper;

import com.example.minesweeper.repository.GameRepository;
import com.example.minesweeper.repository.ScoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LeaderboardTests {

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
    void emptyLeaderboardReturnsAnEmptyList() throws Exception {
        mockMvc.perform(get("/api/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void validDifficultyAndLimitReturnOk() throws Exception {
        mockMvc.perform(get("/api/leaderboard")
                        .param("difficulty", "expert")
                        .param("limit", "10"))
                .andExpect(status().isOk());
    }

    @Test
    void invalidDifficultyReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/leaderboard").param("difficulty", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void invalidLimitsReturnBadRequest() throws Exception {
        for (String limit : new String[]{"0", "-1", "51", "abc"}) {
            mockMvc.perform(get("/api/leaderboard").param("limit", limit))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").exists());
        }
    }
}
