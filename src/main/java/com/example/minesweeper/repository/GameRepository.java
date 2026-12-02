package com.example.minesweeper.repository;

import com.example.minesweeper.model.Game;
import com.example.minesweeper.model.GameStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, Long> {

    long countByStatus(GameStatus status);
}
