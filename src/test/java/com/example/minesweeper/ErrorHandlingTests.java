package com.example.minesweeper;

import com.example.minesweeper.repository.GameRepository;
import com.example.minesweeper.repository.ScoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ErrorHandlingTests {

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
    void junkRequestsNeverCauseA500() throws Exception {
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON).content("{"));
        expectCleanClientError(post("/api/games"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":\"EXPRT\"}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":\"EXPERT\",\"rows\":100}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":\"EXPERT\",\"seed\":\"abc\"}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.TEXT_PLAIN).content("hello"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":null}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":\"\"}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":3}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":[\"EXPERT\"]}"));
        expectCleanClientError(post("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"difficulty\":\"EXPERT\",\"bot\":\"yes\"}"));
        expectCleanClientError(get("/api/games/abc"));
        expectCleanClientError(get("/api/games/1.5"));
        expectCleanClientError(get("/api/games/99999999999999999999"));
        expectCleanClientError(get("/api/games/999"));
        expectCleanClientError(get("/api/games/1/cells/1/1/reveal"));
        expectCleanClientError(patch("/api/games/1"));
        expectCleanClientError(get("/api/nope"));
        expectCleanClientError(get("/api/leaderboard").param("limit", "abc"));
        expectCleanClientError(get("/api/leaderboard").param("limit", "0"));
        expectCleanClientError(get("/api/leaderboard").param("difficulty", "nope"));
    }

    private void expectCleanClientError(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.status").exists());
    }
}
