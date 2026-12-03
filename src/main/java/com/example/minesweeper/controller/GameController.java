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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping
    public ResponseEntity<GameResponse> createGame(@Valid @RequestBody CreateGameRequest request) {
        GameResponse game = gameService.createGame(request);
        return ResponseEntity.created(URI.create("/api/games/" + game.getId())).body(game);
    }

    @GetMapping("/{id}")
    public GameResponse getGame(@PathVariable Long id) {
        return gameService.getGame(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteGame(@PathVariable Long id) {
        gameService.deleteGame(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/cells/{row}/{col}/reveal")
    public GameResponse reveal(@PathVariable Long id, @PathVariable int row, @PathVariable int col) {
        return gameService.reveal(id, row, col);
    }

    @PutMapping("/{id}/cells/{row}/{col}/flag")
    public GameResponse placeFlag(@PathVariable Long id, @PathVariable int row, @PathVariable int col) {
        return gameService.placeFlag(id, row, col);
    }

    @DeleteMapping("/{id}/cells/{row}/{col}/flag")
    public GameResponse removeFlag(@PathVariable Long id, @PathVariable int row, @PathVariable int col) {
        return gameService.removeFlag(id, row, col);
    }

    @PostMapping("/{id}/cells/{row}/{col}/chord")
    public GameResponse chord(@PathVariable Long id, @PathVariable int row, @PathVariable int col) {
        return gameService.chord(id, row, col);
    }

    @PostMapping("/{id}/hint")
    public HintResponse hint(@PathVariable Long id) {
        return gameService.hint(id);
    }
}
