# Minesweeper

Minesweeper is a Spring Boot web application with a browser UI, a REST API, a shared solver, persistent H2 scores, and a Java bot.

## Requirements

- Java 17 or newer
- No separate Maven installation is needed

## Run the Server

```bash
./mvnw spring-boot:run
```

Open http://localhost:8080.

## Run the Bot

From the IDE, run `MinesweeperBot.main()`.

Example arguments:

```text
EXPERT 5 300
```

## Run Tests

```bash
./mvnw test
./mvnw package
```

## API

See [API.md](API.md). The project exposes difficulty presets, game operations, hints, and the leaderboard.

## Try the API

```bash
curl http://localhost:8080/api/difficulties
curl -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{"difficulty":"BEGINNER"}'
curl "http://localhost:8080/api/leaderboard?limit=10"
```

## Design Decisions

- Only the five preset board sizes are supported.
- API coordinates are 1-based.
- Revealing an already-opened cell returns 409.
- Flags use PUT and DELETE for idempotent behavior.
- H2 data is stored in `data/minesweeper`.
- First-click protection and iterative flood fill are handled by the server.
- DTO responses prevent mines from leaking while a game is in progress.
- Optimistic locking prevents simultaneous game updates.
- All client-facing errors use the same JSON shape.

## H2 Console

Open http://localhost:8080/h2-console.

- JDBC URL: `jdbc:h2:file:./data/minesweeper`
- User: `sa`
- Password: empty
