package com.example.minesweeper.controller;

import com.example.minesweeper.dto.CreateGameRequest;
import com.example.minesweeper.dto.GameResponse;
import com.example.minesweeper.dto.HintResponse;
import com.example.minesweeper.service.GameService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping("/api/games")
    public ResponseEntity<GameResponse> createGame(
            @Valid @RequestBody CreateGameRequest request) {
        GameResponse game = gameService.createGame(request);
        return ResponseEntity.created(URI.create("/api/games/" + game.getId()))
                .body(game);
    }

    @GetMapping("/api/games/{id}")
    public GameResponse getGame(@PathVariable Long id) {
        return gameService.getGame(id);
    }

    @DeleteMapping("/api/games/{id}")
    public ResponseEntity<Void> deleteGame(@PathVariable Long id) {
        gameService.deleteGame(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/games/{id}/cells/{row}/{col}/reveal")
    public GameResponse reveal(@PathVariable Long id,
                               @PathVariable int row,
                               @PathVariable int col) {
        return gameService.reveal(id, row, col);
    }

    @PutMapping("/api/games/{id}/cells/{row}/{col}/flag")
    public GameResponse flag(@PathVariable Long id,
                             @PathVariable int row,
                             @PathVariable int col) {
        return gameService.flag(id, row, col);
    }

    @DeleteMapping("/api/games/{id}/cells/{row}/{col}/flag")
    public GameResponse unflag(@PathVariable Long id,
                               @PathVariable int row,
                               @PathVariable int col) {
        return gameService.unflag(id, row, col);
    }

    @PostMapping("/api/games/{id}/cells/{row}/{col}/chord")
    public GameResponse chord(@PathVariable Long id,
                              @PathVariable int row,
                              @PathVariable int col) {
        return gameService.chord(id, row, col);
    }

    @PostMapping("/api/games/{id}/hint")
    public HintResponse hint(@PathVariable Long id) {
        return gameService.hint(id);
    }
}
