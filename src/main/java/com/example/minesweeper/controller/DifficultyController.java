package com.example.minesweeper.controller;

import com.example.minesweeper.dto.DifficultyResponse;
import com.example.minesweeper.model.Difficulty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
public class DifficultyController {

    @GetMapping("/api/difficulties")
    public List<DifficultyResponse> getDifficulties() {
        List<DifficultyResponse> responses = new ArrayList<>();
        for (Difficulty difficulty : Difficulty.values()) {
            DifficultyResponse response = new DifficultyResponse();
            response.setName(difficulty.name());
            response.setRows(difficulty.getRows());
            response.setCols(difficulty.getCols());
            response.setDensityPercent(difficulty.getDensityPercent());
            response.setMines(difficulty.getMines());
            response.setMultiplier(difficulty.getMultiplier());
            responses.add(response);
        }
        return responses;
    }
}
