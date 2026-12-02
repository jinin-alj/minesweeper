package com.example.minesweeper.exception;

public class GameNotFoundException extends RuntimeException {

    public GameNotFoundException(Long id) {
        super("Game " + id + " does not exist");
    }
}
