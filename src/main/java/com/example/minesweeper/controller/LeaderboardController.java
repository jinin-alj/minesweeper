package com.example.minesweeper.controller;

import com.example.minesweeper.dto.LeaderboardEntryResponse;
import com.example.minesweeper.service.ScoreService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class LeaderboardController {

    private final ScoreService scoreService;

    public LeaderboardController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @GetMapping("/api/leaderboard")
    public List<LeaderboardEntryResponse> getLeaderboard(
            @RequestParam(required = false) String difficulty,
            @RequestParam(defaultValue = "10") int limit) {
        return scoreService.getLeaderboard(difficulty, limit);
    }
}
