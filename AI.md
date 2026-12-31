# AI Usage and Development History

## 1.Tool Used
OpenAI ChatGPT (GPT-6.2 Sol), accessed through Codex, was used as an AI-assisted software development tool throughout the implementation of the Live Football World Cup Scoreboard library.

## 2.Scope of Ai Assistance
AI tool was used to determine the edge cases, rules of the game, determinig the best datastructure for the library and reasoning fo using them.

The main areas of assistance included:

- Identifying ambiguous requirements, domain constraints, exceptional scenarios, and boundary conditions.
- Evaluating data structures and their computational complexity for match storage, lookup, updates, removal, and summary ordering.
- Comparing synchronization mechanisms and identifying potential race conditions.
- Generating reference implementations of the public API, domain models, and thread-safe in-memory scoreboard.
- Investigating a failing concurrency test and improving the quality of test data.
- Preparing and refining technical documentation and discussing Git commit organization.
## 3. Design Alternative Reasoning
The following design alternatives were evaluated with AI assistance.

| Design area | Alternatives considered | Proposed approach and technical rationale |
|---|---|---|
| Match storage | ArrayList, HashMap, sorted collections | HashMap provides average-case O(1) lookup, update, and removal by identifier. Team availability checks still require scanning active matches. |
| Match identification | Team names, sequential numeric IDs, UUID | UUID decouples match identity from team names and presentation order. |
| Summary ordering | On-demand sorting, TreeSet, separate sorted index | On-demand sorting reduces implementation complexity and avoids maintaining additional mutable state. |
| Tie-breaking | System timestamps, monotonic sequence counter | A monotonically increasing counter provides deterministic ordering and avoids collisions between equal timestamps. |
| Domain model | Mutable classes, immutable records | Immutable Match and Score values prevent accidental modification of internal state and support consistent snapshots. |
| Synchronization | synchronized, ConcurrentHashMap, ReentrantReadWriteLock | A private monitor protects compound operations and shared state. ConcurrentHashMap alone cannot guarantee atomicity of team availability checks and match insertion. |
| Snapshot generation | Sorting under the lock, copying under the lock and sorting outside it | Sorting immutable snapshots outside the critical section reduces the time the lock is held. |
| Score updates | Incremental updates, replacement of the current score | Replacement semantics allow corrections to previously reported scores. |
| Additional operation | Match lookup, match count, match history, undo | Lookup by team was proposed as a focused extension with limited additional complexity. |

The choice of a particular approach was evaluated in the context of the expected workload and the limited number of simultaneous World Cup matches. The goal was to balance correctness, maintainability, time and space complexity, and implementation simplicity rather than introduce unnecessary infrastructure.
## 4. Prompt History
The following log records the prompts from the main scoreboard development conversation in chronological order. The original Polish wording and spelling are retained. Longer attachments, requirements, and error logs are identified as contextual excerpts or summaries rather than complete verbatim transcripts.

### Prompt 01 — Requirements analysis and project planning

The employer's full coding exercise was provided as context, including the four core operations, summary ordering rules, additional feature, Maven requirement, and documentation requirements.

**Original question:**

> jak rozplanować pracę dla tego zadania, na co muszę zwrócić uwagę jakie są dobre nawyki dla tego typu projektu, jak zadbać o szybkość działania i uniknąć błędów nowicjuszy ( jeśli masz jeszcze jakieś wskazówki to zaproponuj je)

**Outcome:** Proposed development plan, domain constraints, API design, data structures, test strategy, performance considerations, documentation structure, and Git workflow.

### Prompt 02 — Thread safety and multithreading

> zaproponuj zmiany w kodzie dla multithreadingu i thread safety, pamiętaj o użyciu bezpiecznych struktur danych i ich synchronizacji 

**Outcome:** Comparison of multithreading and thread safety, with an explanation of synchronized access, memory visibility, atomicity, and alternative synchronization mechanisms.

### Prompt 03 — Thread-safe implementation

> sprawdzisz czy projekt zawiera wszystkie główne założenia tj. Core Operations (Required)
1. Start a new match
2. Update the score
3. Finish a match
4. Get a summary of matches in progress
Return the matches in progress ordered by:
•
 Total score (descending)
•
 If tied → most recently started match first

**Outcome:** Checked reference Java implementations for Scoreboard, InMemoryScoreboard, Match, Score, synchronized access using a private lock and immutable snapshots for provided assumptions.

## 5.Artifacts and COntext That guided the impementation
The following artifacts and contextual information were used during the AI-assisted development process:

- The original Sportradar coding exercise and its acceptance scenario.
- AI-generated reference code for the scoreboard interface, in-memory implementation, immutable models, and proposed additional operation.
- ScoreboardTest.java, containing 35 additional tests.
- The JUnit 4 assertion failure and concurrency test source supplied for debugging.
- The public GitHub repository overview used for repository organization advice.

These artifacts informed the development process. The final source code in the repository is the authoritative representation of the implemented solution.


## 6. Summary

AI assistance was used to accelerate requirements analysis, evaluate implementation alternatives, generate reference code , identify defects in test scenarios, and improve technical documentation.

The primary objectives were correctness, a predictable public API, maintainable code, deterministic summary ordering, and safe concurrent access without unnecessary architectural complexity.

The final implementation, design decisions, and verification results should reflect the actual repository and remain independently explainable by the author during technical review.
