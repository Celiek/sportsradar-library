# Live Football World Cup Scoreboard

## Overview
Implementation of a lightweight thread-safe library for managing live football
matches during the World Cup. It supports concurrent access from multiple threads and provides a consistent, ordered summary of all matches in progress.

The library does not require a database, web server or eternal runtime dependencies. Its public API is independern od the underlying storage mechanism.

## Features
The library provides Four core operations:
1. Start a new match with an initial score of 0-0.
2. Update the score of an active match.
3. Finish a match and remove it from the scoreboard.
4. Retrieve a summary of all active matches.

Whe sumamry is ordered by total score in descending order. amtches with equla total score are ordered by their start order, with the most recently started match appearing first.

An addtitional operation described below is proposed for retrievieng an active match by team name.

## Prerequisites
- JDK 25 (matching the project's intended compiler)
- Apache Maven compatible with the selected JDK
- JUnit 4.13 for running tests managed by maven

Verufiyng the installed Java and amven versions:
``` bash
java -version
mvn -version
```

## Getting Started

From the repository root, run:

```bash
mvn clean verify
```

This compiles the library, runs the configured tests, and packages the project.

To build the JAR separately:

```bash
mvn clean package
```

The packaged library is generated in the `target/` directory.

## Usage Example

```java
import com.scoreboard.InMemoryScoreboard;
import com.scoreboard.Match;
import com.scoreboard.Scoreboard;

import java.util.List;
import java.util.UUID;

public class Example {

    public static void main(String[] args) {
        Scoreboard scoreboard = new InMemoryScoreboard();

        UUID mexico = scoreboard.startMatch("Mexico", "Canada");
        UUID spain = scoreboard.startMatch("Spain", "Brazil");
        UUID germany = scoreboard.startMatch("Germany", "France");
        UUID uruguay = scoreboard.startMatch("Uruguay", "Italy");
        UUID argentina = scoreboard.startMatch("Argentina", "Australia");

        scoreboard.updateScore(mexico, 0, 5);
        scoreboard.updateScore(spain, 10, 2);
        scoreboard.updateScore(germany, 2, 2);
        scoreboard.updateScore(uruguay, 6, 6);
        scoreboard.updateScore(argentina, 3, 1);

        List<Match> summary = scoreboard.getSummary();

        for (Match match : summary) {
            System.out.printf("%s %d - %s %d%n",
                    match.homeTeam(),
                    match.score().home(),
                    match.awayTeam(),
                    match.score().away());
        }

        scoreboard.finishMatch(uruguay);
    }
}
```

## Public API

The `Scoreboard` interface defines the public contract.

| Operation | Return type | Description |
|---|---|---|
| `startMatch(String homeTeam, String awayTeam)` | `UUID` | Starts a match with a score of 0–0 and returns its identifier. |
| `updateScore(UUID matchId, int homeScore, int awayScore)` | `void` | Replaces the current score of an active match. |
| `finishMatch(UUID matchId)` | `void` | Removes an active match from the scoreboard. |
| `getSummary()` | `List<Match>` | Returns an ordered, unmodifiable snapshot of active matches. |

To use the library, instantiate `InMemoryScoreboard` and interact with it through the `Scoreboard` interface.

## Business Rules and Assumptions

The following assumptions clarify behavior that was not explicitly specified in the exercise:

- A new match always starts with a score of 0–0.
- A team cannot play against itself or participate in more than one active match on the same scoreboard.
- Team names must not be null, empty, or blank.
- Team names are compared without regard to case using locale-independent normalization. Leading and trailing whitespace is ignored.
- Translations, aliases and alternative spellings are not resolved automatically. For example, "Polska" and "Poland" are treated as different identifiers.
- Scores are non-negative integers. A score update replaces both previous values instead of incrementing them.
- Score corrections are allowed, including decreasing a score, because live sports data may require corrections.
- Finished matches are removed permanently from the active scoreboard.
- Both teams become available for new matches after their match finishes.
- Updating or finishing an unknown or already finished match is rejected.
- No active matches results in an empty list rather than null.
- Each scoreboard instance maintains its own independent state.

## Design Decisions

### Architecture

The library follows a small, domain-focused design without unnecessary abstraction layers.

| Component | Responsibility |
|---|---|
| `Scoreboard` | Defines the public API and separates the contract from storage details. |
| `InMemoryScoreboard` | Manages active matches, validates their availability and synchronizes access to shared state. |
| `Match` | Represents an immutable match, including its identifier, teams, score and start order. |
| `Score` | Represents an immutable score and enforces non-negative values. |

A plain Java implementation was chosen over introducing Spring, a database or repository layers. These technologies would add dependencies and complexity without addressing a requirement of the exercise.

### Match Identification

Each match is identified by a UUID. The identifier remains unchanged throughout the life of the match, regardless of score updates.

UUIDs avoid relying on mutable presentation details, such as a match's position in the summary, or on team names as match identifiers. They also allow a new match between the same teams to receive a separate identity after the previous match finishes.

A sequential numeric identifier would also be valid and potentially cheaper to generate. UUID was chosen for convenience and independence from the start-order counter.

### Data Structures

Active matches are stored in a `HashMap<UUID, Match>`.

A hash map provides efficient average-case lookup, update and removal by identifier. An ArrayList would require a linear search for those operations.

Team availability checks scan the active matches. A secondary team index could improve these checks but would introduce additional state that must remain consistent with the match map.

The summary is sorted on demand rather than maintained in a separate sorted collection. This favors a simple implementation for the expected small number of simultaneous World Cup matches.

### Summary Ordering

The comparator orders matches by total score and then by start order, both in descending order.

An internal monotonically increasing counter determines start order. A counter avoids ambiguity when multiple matches start within the same clock tick and avoids relying on the system clock.

The original start order is preserved during score updates. For concurrent start operations, order is determined by the order in which the matches are successfully registered under the lock.

Total score is calculated using a long value to avoid integer overflow when adding two valid int scores.

### Immutability

Both Match and Score are Java records containing immutable values.

An existing Match is not modified when its score changes. Instead, a new Match instance replaces the previous entry in the map while retaining the same identifier, team names and start order.

The returned summary is an unmodifiable list of immutable objects. A caller cannot modify the scoreboard indirectly, and an earlier snapshot is unaffected by subsequent score changes.

### Input Validation and Error Handling

Validation is performed before changing shared state. Domain validation is enforced by Match and Score, while the scoreboard validates rules involving active matches.

Standard Java exceptions were chosen to keep the library small and make failures explicit.

| Exception | Condition |
|---|---|
| IllegalArgumentException | Invalid team names, a team playing itself, or a negative score. |
| IllegalStateException | A team already participates in an active match. |
| NoSuchElementException | An update or finish operation references an unknown or finished match. |
| NullPointerException | A null match identifier is passed to update or finish. |
| ArithmeticException | The internal start-order counter exceeds the range of long. |

Rejected operations do not change the existing matches or their scores.

### Thread Safety

The scoreboard is designed for concurrent use by multiple caller-managed threads.

A private lock object and synchronized blocks protect shared mutable state, including the match map and the start-order counter.

Checking team availability and inserting a match are performed in the same critical section. This prevents a check-then-act race in which two concurrent requests could start matches involving the same team.

Synchronization also ensures that changes made by one thread are visible to threads acquiring the same lock.

The summary is produced in three steps:

1. Copy the active match references while holding the lock.
2. Release the lock and sort the snapshot.
3. Return an unmodifiable list.

Sorting outside the critical section reduces the time during which other operations are blocked. Since Match and Score are immutable, the snapshot remains consistent even when newer updates occur.

A ConcurrentHashMap alone would not ensure the atomicity of compound business operations. A ReentrantReadWriteLock was also considered, but its additional complexity was not justified by measured performance requirements.

The library does not create its own threads or executor services. Thread management is the responsibility of the calling application.

## Additional Feature

**Proposed feature — confirm implementation and tests before submission.**

### Find an active match by team name

Proposed public operation:

```java
Optional<Match> findMatchByTeam(String teamName);
```

This operation retrieves an active match in which the specified team is participating, whether as the home or away team. Team names follow the same normalization rules as the core operations.

If the team has no active match, the operation returns Optional.empty(). Invalid team names result in IllegalArgumentException.

The feature was chosen because users of live sports data may need information about a particular team without retrieving and sorting the entire scoreboard. The existing assumption that a team cannot participate in two active matches ensures that at most one result is returned.

The lookup is performed under the same lock as the core operations. It does not expose mutable internal state.

This feature should be introduced in a distinct Git commit together with its tests and documentation.

## Performance and Time Complexity

Let n represent the number of active matches.

| Operation | Time complexity | Auxiliary space |
|---|---|---|
| Start match | O(n) expected | O(1)* |
| Update score | O(1) average | O(1) |
| Finish match | O(1) average | O(1) |
| Get summary | O(n log n) | O(n) |
| Find match by team (proposed) | O(n) expected | O(1) |

*Excludes occasional internal map resizing. HashMap iteration depends on its size and capacity, so the table assumes typical map capacity and bounded team-name lengths.

The scoreboard stores O(n) active match data. The analysis excludes lock contention and time spent waiting for other threads.

The performance estimates are theoretical rather than measured benchmark results. For a World Cup scoreboard, the expected number of active matches is small, so simplicity and correctness take priority over maintaining multiple indexes.

## Testing

The testing strategy uses JUnit 4 and exercises the library through its public API. External mocks are unnecessary because the implementation has no external runtime dependencies.

Run all configured tests:

```bash
mvn test
```

Run the additional core test suite:

```bash
mvn -Dtest=ScoreboardRemainingTest test
```

### Unit Tests

The unit tests cover the four required operations, including initial scores, score replacement, corrections, match removal and ordering of active matches.

The acceptance scenario supplied with the exercise verifies that the expected five matches are returned in the correct order.

Tests use independent scoreboard instances and descriptive names.

### Edge Cases

Validation and boundary tests cover invalid team names, duplicate active teams, negative scores, unknown and finished matches, empty summaries, large scores and unmodifiable returned collections.

Tests also verify that rejected operations do not corrupt the previous state.

### Concurrency Tests

Concurrency tests use ExecutorService, CountDownLatch and Future to exercise operations from multiple threads with bounded waiting.

The scenarios include concurrently starting independent matches, competing for the same team, updating independent matches, retrieving summaries during updates, and racing a score update against match completion.

The tests verify business invariants without assuming which competing thread acquires the lock first. Concurrency tests increase confidence but do not prove the absence of all possible concurrency defects.

Tests for the proposed additional feature should cover home and away teams, normalization, missing teams, invalid input and completed matches.

## Trade-offs and Limitations

- All match data is stored in memory and is lost when the process terminates.
- Finished matches are not retained, and historical scores are not available.
- The private lock serializes writes within a scoreboard instance. This simplifies atomicity at the cost of possible contention under high load.
- The start order is determined by successful registration rather than an externally supplied kickoff timestamp.
- Concurrent updates to the same match follow last-write-wins semantics in lock acquisition order. The library cannot detect stale or out-of-order sports data.
- Team availability checks scan active matches, and the summary is sorted on demand.
- Team identity is based on normalized names, not an external catalogue of team identifiers.
- The library does not provide persistence, network APIs or distributed synchronization.

These trade-offs favor a small, testable solution that matches the exercise requirements without adding unnecessary infrastructure.

## Possible Future Improvements

If real-world usage or measurements justified further development, the following improvements could be considered:

- A secondary team index for faster team availability checks and lookups.
- Benchmarking with JMH to measure representative read and write workloads.
- A cached immutable summary, invalidated after state changes, for read-heavy workloads.
- External team identifiers and event versioning to address aliases and stale updates.

These are potential extensions, not implemented features. They are intentionally outside the current scope.
