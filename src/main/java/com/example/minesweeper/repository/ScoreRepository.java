package com.example.minesweeper.repository;

import com.example.minesweeper.model.Difficulty;
import com.example.minesweeper.model.Score;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScoreRepository extends JpaRepository<Score, Long> {

    List<Score> findAllByOrderByScoreDescElapsedSecondsAscFinishedAtAsc();

    List<Score> findByDifficultyOrderByScoreDescElapsedSecondsAscFinishedAtAsc(Difficulty difficulty);
}
