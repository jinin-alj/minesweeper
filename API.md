# Minesweeper API – Contract

This file is our **agreement**. Person A (game engine) and Person B (everything around it)
both code against it, so neither of us has to wait for the other.
**If you want to change something here, tell your teammate first.**

Base URL: `http://localhost:8080`
All requests and responses use JSON (`Content-Type: application/json`).

---

## 1. Basic rules

### 1.1 Difficulties (presets)

The player picks one of 5 presets from a menu. Custom sizes are **not** supported.

| Name           | Board   | Cells | Mine density | Mines | Score multiplier |
|----------------|---------|-------|--------------|-------|------------------|
| `BEGINNER`     | 10 × 10 | 100   | 20 %         | 20    | 1                |
| `INTERMEDIATE` | 20 × 20 | 400   | 21 %         | 84    | 2                |
| `ADVANCED`     | 30 × 30 | 900   | 22 %         | 198   | 3                |
| `EXPERT`       | 40 × 40 | 1600  | 23 %         | 368   | 4                |
| `IMPOSSIBLE`   | 50 × 50 | 2500  | 25 %         | 625   | 5                |

- `mines = Math.round(rows × cols × density / 100.0)`. With these sizes it's always a whole number,
  but we keep the rounding so the formula stays correct if a preset changes.
- The largest board is 50 × 50. That limit comes from the presets, so no other size can exist.
- Difficulty names are **case-insensitive** and spaces around them are ignored:
  `"expert"`, `"Expert"` and `" EXPERT "` all work.

### 1.2 Coordinates start at 1

- Row 1, column 1 is the **top-left** cell. The largest valid row/column is the board size (10, 20, 30, 40 or 50).
- People count from 1, so the API counts from 1. Java arrays count from 0, so
  **the service subtracts 1 in exactly one place** when a request comes in. All code inside uses 0-based indexes.
- ⚠️ JSON arrays always start at 0: in the response, `board[0][0]` is the cell the API calls row 1, col 1.

### 1.3 Cell symbols (in the `board` of every response)

| Symbol    | Meaning                                         | When it can appear      |
|-----------|-------------------------------------------------|-------------------------|
| `H`       | hidden                                          | always                  |
| `F`       | flagged                                         | always                  |
| `0` – `8` | revealed, number of mines around it             | always                  |
| `*`       | a mine                                          | only after the game is LOST |
| `X`       | the mine(s) that exploded                       | only after the game is LOST |
| `W`       | wrong flag (there was no mine there)            | only after the game is LOST |

- While the game is `IN_PROGRESS`, a response **never** shows where the mines are.
- After a **win**, every mine is shown as `F`.

### 1.4 Game rules

- **First click is always safe.** Mines are placed *after* the first reveal, never on the clicked cell
  or its 8 neighbours.
- Revealing a `0` opens all its neighbours automatically (flood fill, done with a loop and a queue,
  **not** recursion, so big boards can't cause a `StackOverflowError`).
- **Win:** every non-mine cell is revealed. Flags are not needed to win.
- **Lose:** a mine is revealed (by `reveal` or by `chord`).
- Flags can be placed before the first click. More flags than mines is allowed.
- `minesRemaining = mines − flags` and may become negative, like in real Minesweeper.

### 1.5 Timer

- Starts on the **first reveal** (not when the game is created, not when placing flags).
- Stops when the game is won or lost.
- The server saves the times; the client never sends a time. `elapsedSeconds` is in every game response.
- If the server restarts during a game, the downtime counts towards the timer (documented, accepted).

### 1.6 Hints

- Max **3 hints per game**.
- A hint **does not reveal** the cell. It only says which cell is safe; the UI highlights it.
- How the server picks the cell, in this order:
  1. `DEDUCED`: a hidden cell the solver can prove is safe from the visible numbers.
  2. `LUCKY`: if nothing can be deduced, a random hidden safe cell.
  3. `WRONG_FLAG`: if every safe cell left is under a (wrong) flag, it points to one of those flags.
- Asking again **before making a move** returns the same hint and does **not** use up another hint.
  Any successful reveal / flag / unflag / chord clears the stored hint.

### 1.7 Score and leaderboard

Calculated once, when the game ends (won **or** lost):

```
score = safeCellsRevealed × multiplier
      + (won ? 1000 × multiplier : 0)
      − 2 × elapsedSeconds
      − 100 × hintsUsed
score is never below 0
```

Example: BEGINNER won in 60 s with no hints → `80 × 1 + 1000 − 120 = 960`.

- The score is saved as its **own record**. Deleting a game does **not** delete its score.
- Games created by the bot (`"bot": true`) get a score but are **not** shown on the leaderboard.
- Leaderboard order: highest score first; if equal, faster time first; if still equal, older game first.

### 1.8 Limits

- Max **100 games IN_PROGRESS** at the same time. Creating one more → 409.
- If two requests change the same game at the same moment, one wins and the other gets 409
  (JPA `@Version`).

---

## 2. Endpoints

| Method | Path | Body | Success |
|--------|------|------|---------|
| GET    | `/api/difficulties` | – | 200 list of presets |
| POST   | `/api/games` | `{"difficulty":"EXPERT"}` | 201 + `Location` header + game |
| GET    | `/api/games/{id}` | – | 200 game |
| DELETE | `/api/games/{id}` | – | 204 (no body) |
| POST   | `/api/games/{id}/cells/{row}/{col}/reveal` | – | 200 game |
| PUT    | `/api/games/{id}/cells/{row}/{col}/flag` | – | 200 game |
| DELETE | `/api/games/{id}/cells/{row}/{col}/flag` | – | 200 game |
| POST   | `/api/games/{id}/cells/{row}/{col}/chord` | – | 200 game |
| POST   | `/api/games/{id}/hint` | – | 200 hint |
| GET    | `/api/leaderboard?difficulty=EXPERT&limit=10` | – | 200 list of scores |

Every cell action returns the **whole game**, even if nothing changed, so the UI can always just redraw.

### 2.1 `GET /api/difficulties`

```json
[
  { "name": "BEGINNER", "rows": 10, "cols": 10, "densityPercent": 20, "mines": 20, "multiplier": 1 },
  { "name": "INTERMEDIATE", "rows": 20, "cols": 20, "densityPercent": 21, "mines": 84, "multiplier": 2 }
]
```
(…all 5, in order from easiest to hardest. The UI builds its menu from this list.)

### 2.2 `POST /api/games` – create a game

Request:
```json
{ "difficulty": "BEGINNER", "bot": false, "seed": 12345 }
```

| Field        | Required | Type    | Meaning |
|--------------|----------|---------|---------|
| `difficulty` | yes      | text    | one of the 5 preset names |
| `bot`        | no       | boolean | `true` if the bot created it (default `false`) |
| `seed`       | no       | number  | same seed + same first click = same mines. For tests. |

Response `201 Created`, header `Location: /api/games/7`, body = game (see 2.3).

| Situation | Status |
|-----------|--------|
| body missing, empty, or not valid JSON | 400 |
| `difficulty` missing, `null` or `""` | 400 |
| `difficulty` is not one of the 5 names (`"EXPRT"`, `"3"`) | 400, message lists the 5 valid names |
| `difficulty` has the wrong type (`["EXPERT"]`, `{}`) | 400 |
| an unknown field, e.g. `"rows": 100` | 400 (custom sizes are not supported) |
| `bot` or `seed` with the wrong type (`"seed": "abc"`) | 400 |
| `Content-Type` is not JSON | 415 |
| already 100 games in progress | 409 |

### 2.3 The game object (returned by most endpoints)

```json
{
  "id": 7,
  "difficulty": "BEGINNER",
  "status": "IN_PROGRESS",
  "rows": 10,
  "cols": 10,
  "mines": 20,
  "minesRemaining": 19,
  "elapsedSeconds": 42,
  "hintsLeft": 3,
  "score": null,
  "board": [
    ["0","1","H","H","H","H","H","H","H","H"],
    ["0","1","F","H","H","H","H","H","H","H"]
  ]
}
```
(`board` always has `rows` lists with `cols` symbols each; shortened here.)

- `status`: `IN_PROGRESS`, `WON` or `LOST`.
- `elapsedSeconds`: 0 before the first reveal.
- `score`: `null` while in progress, a number once the game is over.

### 2.4 `GET /api/games/{id}` and `DELETE /api/games/{id}`

| Situation | Status |
|-----------|--------|
| game exists (any status) | GET 200 / DELETE 204 |
| id is a number but no such game (`999`, `-5`, `0`) | 404 |
| id is not a whole number or too big (`abc`, `1.5`, `99999999999999999999`) | 400 |

### 2.5 Cell actions

Common to `reveal`, `flag` (PUT/DELETE) and `chord`:

| Situation | Status |
|-----------|--------|
| no such game | 404 |
| `row`/`col` not a whole number (`abc`, `1.5`, `99999999999`) | 400 |
| `row`/`col` outside `1..size` (`0`, `-1`, `11` on BEGINNER) | 400, e.g. `"row must be between 1 and 10"` |
| game is already `WON` or `LOST` | 409 |
| wrong HTTP method (e.g. `GET .../reveal`) | 405 |

**`POST .../reveal`**

| Cell is… | Result |
|----------|--------|
| hidden (`H`) | revealed → 200 (may flood fill, win or lose) |
| flagged (`F`) | 409 – remove the flag first (protects against misclicks) |
| already revealed | 409 – nothing changes (the UI ignores this 409 silently) |

**`PUT .../flag`** – place a flag (idempotent)

| Cell is… | Result |
|----------|--------|
| hidden | flag placed → 200 |
| already flagged | nothing changes → 200 (same request twice = same result) |
| revealed | 409 |

**`DELETE .../flag`** – remove a flag (idempotent)

| Cell is… | Result |
|----------|--------|
| flagged | flag removed → 200 |
| hidden or revealed (no flag there) | nothing changes → 200 |

**`POST .../chord`** – click a revealed number to open all its unflagged neighbours

| Cell is… | Result |
|----------|--------|
| revealed number whose flags around it = its number | neighbours revealed → 200 (may flood fill, win, or **lose if a flag was wrong**) |
| revealed number, but flags around it ≠ its number | 409, e.g. `"this 3 has 2 flags around it"` |
| revealed `0` | 409 (nothing to chord) |
| hidden or flagged | 409 |

Cells at the corners and edges simply have fewer than 8 neighbours.

### 2.6 `POST /api/games/{id}/hint`

Response `200`:
```json
{ "row": 4, "col": 7, "reason": "DEDUCED", "hintsLeft": 2 }
```
`reason`: `DEDUCED`, `LUCKY` or `WRONG_FLAG` (see 1.6).

| Situation | Status |
|-----------|--------|
| no such game | 404 |
| before the first reveal | 409, `"your first click is always safe, click anywhere"` |
| game is over | 409 |
| no hints left | 409 |
| same request again before any move | 200, same hint, `hintsLeft` unchanged |

### 2.7 `GET /api/leaderboard`

Query parameters (both optional):

| Param        | Default | Allowed |
|--------------|---------|---------|
| `difficulty` | all     | one of the 5 names (case-insensitive) |
| `limit`      | 10      | 1 – 50 |

Response `200`:
```json
[
  { "rank": 1, "score": 960, "difficulty": "BEGINNER", "won": true,
    "elapsedSeconds": 60, "hintsUsed": 0, "finishedAt": "2026-12-01T10:15:30", "gameId": 7 }
]
```

| Situation | Status |
|-----------|--------|
| no scores yet | 200 with `[]` (an empty list is a valid answer, **not** 404) |
| `difficulty` not one of the 5 names | 400 |
| `limit` is `0`, `-1`, `51`, `abc` | 400 |

---

## 3. Errors

### 3.1 Every error has the same format

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "This cell is already revealed",
  "path": "/api/games/7/cells/3/4/reveal"
}
```

- `message` explains the problem in plain words.
- **Never** a stack trace, never an HTML error page.

### 3.2 Status codes we use

| Code | When |
|------|------|
| 200 | OK |
| 201 | game created |
| 204 | game deleted |
| 400 | the request itself is wrong (bad JSON, wrong type, out of range, unknown value) |
| 404 | the game or the URL doesn't exist |
| 405 | wrong HTTP method for this URL |
| 409 | the request is fine, but not allowed **right now** (game over, cell already revealed, no hints left, too many games, two requests at once) |
| 415 | body is not JSON |
| 500 | **should never happen.** Only if we have a bug. Message: `"Unexpected error. It has been logged."` The full error goes to the server console. |

### 3.3 Exceptions (package `exception`, written by B, thrown by A)

All three extend `RuntimeException` (unchecked, see Session 20).

| Our exception | Status | Example |
|---------------|--------|---------|
| `GameNotFoundException` | 404 | `"Game 999 does not exist"` |
| `InvalidRequestException` | 400 | `"row must be between 1 and 10"` |
| `InvalidMoveException` | 409 | `"This cell is already revealed"` |

`GlobalExceptionHandler` (`@RestControllerAdvice`) has one `@ExceptionHandler` method **per exception**,
specific ones first and the catch-all last:

| Exception (thrown by us or by Spring) | Status |
|---------------------------------------|--------|
| `GameNotFoundException` | 404 |
| `InvalidRequestException` | 400 |
| `InvalidMoveException` | 409 |
| `HttpMessageNotReadableException` (bad/missing JSON, wrong types, unknown fields) | 400 |
| `MethodArgumentNotValidException` (`@NotBlank` etc. failed) | 400 |
| `MethodArgumentTypeMismatchException` (`abc` in the URL or a query param) | 400 |
| `HttpRequestMethodNotSupportedException` | 405 |
| `HttpMediaTypeNotSupportedException` | 415 |
| `NoResourceFoundException` (unknown URL) | 404 |
| `ObjectOptimisticLockingFailureException` (two requests at once) | 409 |
| `Exception` (anything else = a bug) | 500, logged |

Why list Spring's exceptions explicitly? Without them, the final `Exception` handler would catch them too and
turn every one of them into a 500.

---

## 4. Internal contract between A and B

### 4.1 Packages (`src/main/java/com/example/minesweeper/…`)

| Package | Contents | Owner |
|---------|----------|-------|
| `controller` | `GameController`, `DifficultyController`, `LeaderboardController` | A / B / B |
| `service` | `GameService`, `ScoreService` | A / B |
| `model` | `Game` (entity), `GameStatus`, `Difficulty`, `Score` (entity) | A / A / B / B |
| `repository` | `GameRepository`, `ScoreRepository` | A / B |
| `dto` | `CreateGameRequest`, `GameResponse`, `HintResponse` (A) · `DifficultyResponse`, `LeaderboardEntryResponse` (B). Plain classes with a no-arg constructor, getters and setters, like `PersonForm` in the prototype | A / B |
| `exception` | the 3 exceptions, `ErrorResponse`, `GlobalExceptionHandler` | B |
| `solver` | `Solver`, `Position` | B |
| `client` | `MinesweeperBot` (has its own `main()`) | B |
| `src/main/resources/static` | `index.html` (the UI) | B |

### 4.2 `Difficulty` (B)

```java
public enum Difficulty {
    BEGINNER(10, 10, 20, 1), INTERMEDIATE(20, 20, 21, 2), ADVANCED(30, 30, 22, 3),
    EXPERT(40, 40, 23, 4), IMPOSSIBLE(50, 50, 25, 5);

    // fields: rows, cols, densityPercent, multiplier + getters
    public int getMines()   // Math.round(rows * cols * densityPercent / 100.0)

    // "expert", " Expert " -> EXPERT; anything else -> InvalidRequestException listing the 5 names
    public static Difficulty fromText(String text)
}
```
The create request keeps `difficulty` as a **String**, and the service calls `Difficulty.fromText(...)`.
That way, body and query parameter follow exactly the same rule.

### 4.3 `Solver` (B writes it, A's hint and B's bot both use it)

```java
public class Position {          // 0-based, internal
    private final int row;
    private final int col;
    // constructor + getters
}

@Component                       // a Spring bean, so A can inject it; the bot simply uses new Solver()
public class Solver {
    // board = exactly the "board" field of the game response ("H", "F", "0".."8")
    public List<Position> findSafeCells(List<List<String>> board)
    public List<Position> findMines(List<List<String>> board)
}
```
Rules:
1. If a number = (hidden + flagged neighbours), all its hidden neighbours are mines.
2. If a number = flagged neighbours, all its other hidden neighbours are safe.

The bot adds 1 to the positions before calling the API.

### 4.4 Score hook (B writes it, A calls it)

When a game becomes `WON` or `LOST`, `GameService` calls:
```java
scoreService.recordFinishedGame(game);
```
`ScoreService` calculates the score (formula 1.7) and returns it, so A can put it in the game.
It saves a `Score` row **only if the game is not a bot game** (that is how bot games stay off the leaderboard).
A calls it **exactly once per game**, at the moment the status changes from `IN_PROGRESS` to `WON` or `LOST`.
For this, `Game` (A) offers these getters:
`getId()`, `getDifficulty()`, `getStatus()`, `getSafeCellsRevealed()`, `getElapsedSeconds()`, `getHintsUsed()`, `isBot()`.

### 4.5 Storing a game (A)

One row per game, not one row per cell. The board is kept as text, one character per cell:
- `mineLayout`: `'1'` = mine, `'0'` = no mine (`null` until the first click)
- `cellStates`: `'H'` hidden, `'F'` flagged, `'R'` revealed, `'X'` exploded mine (only after losing)

Cell `(r, c)` (0-based) is character number `r * cols + c`.

Both strings are up to 2,500 characters long, so they need `@Column(length = 2500)`
(the default database column is only 255 characters).

### 4.6 The bot reuses `GameResponse`

The bot reads game responses into A's `GameResponse` class. That only works if `GameResponse` has a
**public no-arg constructor and a setter for every field** (Jackson fills it in through the setters).

### 4.7 Sync points (who pushes what, when)

| # | When (approx.) | Who → whom | What |
|---|----------------|------------|------|
| 1 | today, ~45 min after splitting | B → A | `Difficulty`, the 3 exceptions, `ErrorResponse`, `GlobalExceptionHandler` |
| 2 | today, ~20:30 | A → B | `GameResponse`, `CreateGameRequest`, working create / get / reveal / flag endpoints |
| 3 | today, 21:00–22:00 | together | integration: play a whole game with curl, try the junk requests |
| 4 | tomorrow, ~11:00 | B → A | `Solver` + `Position` (with tests) → A builds the hint |
| 5 | tomorrow, ~13:00 | B → A | `ScoreService.recordFinishedGame` → A connects the score hook |
| – | tomorrow, 16:00 | both | swap and attack each other's code |
| – | tomorrow, 19:00 | both | README, fresh clone + build, code walkthrough |
| – | tomorrow, 22:00 | both | submit (midnight is the buffer) |
