# Assignment 3: Automated Test Generation and Fuzzing

**Team Members:** Joaquín Baldevenito, Emiliano Bernal, Valentín Marcial

**Execution Modes:** Each test suite uses a dedicated Maven profile: `manual` (default: `BoardTest`, `CellTest`, `MovementTest`), `randoop` (`randoopTests.RegressionTest`), and `evosuite` (`*_ESTest`).

```bash
mvn clean test jacoco:report -P<profile>               # Run tests + generate coverage report (target/site/jacoco/)
mvn test-compile pitest:mutationCoverage -P<profile>   # Run mutation testing (target/pit-reports/)
mvn clean compile && python3 fuzzer.py                # Run fuzzer (with -ea enabled)

```

---

# Phase 1: Automated Test Generation with EvoSuite

## Coverage Metrics: Randoop vs. EvoSuite

### Measurement Methodology

All three suites were evaluated under identical conditions using JaCoCo and PIT (v1.15.0), using the execution commands defined in *Execution Modes* with their respective profile.

Generation of automated suites (historical run; the reproducible commands are in `RUN.md` and `runEvosuite.sh`):

```bash
# Randoop historical run (--time-limit=30, all 3 classes generated together)
mvn clean compile
java -cp "lib/randoop-all-4.3.4.jar:target/classes" randoop.main.Main gentests \
  --testclass=ar.edu.unrc.game2048.Cell \
  --testclass=ar.edu.unrc.game2048.Board \
  --testclass=ar.edu.unrc.game2048.Movement \
  --time-limit=30 --junit-output-dir=src/test/java --junit-package-name=randoopTests

# EvoSuite historical run (search_budget=60 per class)
java -jar evosuite-1.0.6.jar -projectCP target/classes -class <Class> \
  -Dsearch_budget=60 -Dtest_dir=src/test/java -Duse_separate_classloader=false

```

### Global Summary

| Suite | Tests | Line Coverage | Branch Coverage | Mutation Coverage | Test Strength | Uncovered Mutants |
| --- | --- | --- | --- | --- | --- | --- |
| Manual | 101 | 76% | 74% | 75% (177/237) | 100% | 60 |
| Randoop | 1243 | 71% | 66% | 62% (148/237) | 95% | 82 |
| EvoSuite | 83 | 82% | 80% | 74% (175/237) | 89% | 40 |

### Mutation Coverage by Class

| Class | Manual | Randoop | EvoSuite |
| --- | --- | --- | --- |
| Board | 83% | 63% | 78% |
| Cell | 74% | 71% | 88% |
| Movement | 100% | 100% | 100% |
| AddRandomTile | 0% | 0% | 17% |
| AddTileDeterministic | 100% | 67% | 33% |
| MainCLI | 0% | 0% | 0% |

### Manual Suite

| Class | Line Coverage | Branch Coverage | Mutation Coverage | Test Strength |
| --- | --- | --- | --- | --- |
| Board | 90% | 80% | 83% (110/132) | 100% |
| Board.Position | 100% | 90% | — | — |
| Board.Direction | 100% | n/a | — | — |
| Cell | 80% | 76% | 74% (31/42) | 100% |
| Movement | 98% | 95% | 100% (33/33) | 100% |
| Movement.MoveResult | 100% | n/a | — | — |
| AddRandomTile | 0% | 0% | 0% (0/6) | n/a |
| AddTileDeterministic | 100% | 100% | 100% (3/3) | 100% |
| MainCLI | 0% | 0% | 0% (0/21) | n/a |

**Global:** Line: 76% | Branch: 74% | Mutation Coverage: 75% | Test Strength: 100%

*Difference from Assignment 2:* In Assignment 2, the manual suite reported 88% line coverage, 90% branch coverage, and 88% mutation coverage. These values are lower here because the same suite was evaluated against the updated codebase: `repOK()` methods were introduced in `Board` and `Cell`, the merging logic in `Cell` was revised, and the `AddRandomTile` / `AddTileDeterministic` strategies were added. Because the existing manual tests do not exercise this newly introduced code (e.g., `AddRandomTile` remains at 0%), the overall coverage metrics decrease accordingly.

### Randoop Suite (--time-limit=30)

Randoop generated 1243 regression tests (`RegressionTest0`: 500, `RegressionTest1`: 500, `RegressionTest2`: 243), producing no invalid tests or error-revealing test cases.

| Class | Line Coverage | Branch Coverage | Mutation Coverage | Test Strength |
| --- | --- | --- | --- | --- |
| Board | 79% | 64% | 63% (83/132) | 93% |
| Board.Position | 92% | 80% | — | — |
| Board.Direction | 100% | n/a | — | — |
| Cell | 77% | 79% | 71% (30/42) | 100% |
| Movement | 98% | 95% | 100% (33/33) | 100% |
| Movement.MoveResult | 100% | n/a | — | — |
| AddRandomTile | 0% | 0% | 0% (0/6) | n/a |
| AddTileDeterministic | 100% | 100% | 67% (2/3) | 67% |
| MainCLI | 0% | 0% | 0% (0/21) | n/a |

**Global:** Line: 71% | Branch: 66% | Mutation Coverage: 62% | Test Strength: 95%

### EvoSuite Suite (search_budget=60 per class)

| Class | Line Coverage | Branch Coverage | Mutation Coverage | Test Strength |
| --- | --- | --- | --- | --- |
| Board | 96% | 82% | 78% (103/132) | 89% |
| Board.Position | 92% | 90% | — | — |
| Board.Direction | 100% | n/a | — | — |
| Cell | 94% | 92% | 88% (37/42) | 92% |
| Movement | 98% | 95% | 100% (33/33) | 100% |
| Movement.MoveResult | 100% | n/a | — | — |
| AddRandomTile | 88% | 50% | 17% (1/6) | 20% |
| AddTileDeterministic | 100% | 100% | 33% (1/3) | 33% |
| MainCLI | 0% | 0% | 0% (0/21) | n/a |

**Global:** Line: 82% | Branch: 80% | Mutation Coverage: 74% | Test Strength: 89%

#### Technical Note: PIT with EvoSuite Test Suites

The test files generated by EvoSuite are not plain JUnit tests: they rely on `@RunWith(EvoRunner.class)` and scaffolding classes provided by the `evosuite-standalone-runtime`. This runtime intercepts and mocks non-deterministic system operations (`Random`, system clock, filesystem, network) to ensure reproducible test outcomes.

PIT performs mutation testing by hot-swapping already loaded classes with mutated bytecode derived from the original `.class` files. The JVM only allows class redefinition if method implementations change, not if class hierarchies or interfaces are altered. Because the mutant does not contain the synthetic interfaces injected by EvoSuite, the JVM rejects the redefinition:

```
java.lang.UnsupportedOperationException: class redefinition failed: attempted to change superclass or interfaces

```

When using `pitest-junit5-plugin` under the `evosuite` profile, this exact issue occurred: 197 out of 237 mutants failed with `RUN_ERROR`. Because PIT treats execution errors as "killed" mutants by default, it produced an inflated, false 83% mutation score. Removing this plugin and allowing PIT to execute through native JUnit 4 support resolved the issue completely (0 `RUN_ERROR`), yielding the verified numbers reported in the tables.

---

## EvoSuite Test Suite Inspection

**What kinds of inputs did EvoSuite generate?**
EvoSuite generated mostly standard domain inputs: `new Board()` (invoked 32 times), small board dimensions (`new Board(1)`, `new Board(3)`), deep copies (`new Board(board0)`), and valid cells (`new Cell(2)`, `new Cell(8)`, `new Cell(0)`). It also systematically probed boundary values to cover validation branches: invalid values for `Cell` (`new Cell(-404)`, `new Cell(1)`, `new Cell(2388)`), out-of-bounds coordinates (`new Board.Position(2048, 3775)`, `new Board.Position(4, -2660)`), malformed direction strings (`Board.Direction.valueOf("7PD,jy")`), and explicit `null` parameters. Additionally, it constructed boards using `AddRandomTile` and leveraged `Random.setNextRandom(...)` from its runtime to stabilize non-deterministic tile generation.

**Are the test oracles meaningful, or are they mostly regression assertions?**
They are primarily regression assertions: they freeze the observed implementation behavior at the time of generation rather than asserting expected domain requirements. For instance, there are numerous assertions such as `assertEquals(4, board0.getSize())`, `assertEquals(0, board0.getScore())`, along with repetitive checks on constants (e.g., `assertEquals(2048, Board.WINNING_VALUE)` asserted multiple times within the same test method). The most valuable assertions are:

* `assertTrue(board0.repOK())`, automatically incorporated by EvoSuite upon detecting the invariant method.
* Explicit exception verifications (`fail(...)` + `verifyException(...)`, occurring 37 times), which validate that constructor checks and bounds checking correctly reject invalid inputs.

None of the generated assertions express deep game semantics, such as verifying that moving left merges two adjacent `2` tiles into a `4` and updates the accumulated score accordingly.

**Did EvoSuite find bugs?**
No bugs were uncovered. All thrown exceptions correspond to expected defensive checks in the code: out-of-bounds board coordinates (`IndexOutOfBoundsException`), invalid `Cell` values, and non-existent `Board.Direction` enum values. No generated test exposed genuine logical flaws.

---

## Comparison: EvoSuite vs. Randoop

| Aspect | Randoop | EvoSuite |
| --- | --- | --- |
| Search Strategy | Feedback-directed random sequence generation | Coverage-guided genetic algorithms (branch distance) |
| Suite Size | 1243 tests | 83 tests |
| Line / Branch Coverage | 71% / 66% | 82% / 80% |
| Mutation Coverage | 62% | 74% |
| Test Strength | 95% | 89% |
| Uncovered Mutants | 82 | 40 |

**Similarities:** Both tools produce regression oracles based on existing behavior, leverage `repOK()` methods as representation checks, and fail to cover `MainCLI` due to its dependence on `System.in` interactive streams rather than method-level APIs. Both achieve 100% mutation coverage on `Movement`.

## Synthesis: EvoSuite vs. Randoop vs. Manual Testing

* **EvoSuite** achieves higher overall coverage with substantially fewer test cases by using fitness functions to target missing branches. Consequently, it kills more mutants (175 vs. 148) and leaves fewer uncovered (40 vs. 82).
* **Randoop** produces tests with higher individual test strength (95% vs. 89%), meaning that when it does execute code, its assertions are tighter. Conversely, EvoSuite sometimes executes paths without asserting specific state transitions; for example, in `AddRandomTile`, it covers 88% of the lines but kills only 1 out of 6 mutants.
* **Integration:** Randoop integrates cleanly into build pipelines as plain JUnit tests, requiring no runtime dependencies. EvoSuite requires an external runtime and bytecode instrumentation, introducing incompatibilities with tools like PIT when modern test runners are present.
* **Maintainability & Readability:** Both tools produce brittle, low-readability tests. Randoop generates overwhelming numbers of repetitive tests, while EvoSuite generates lengthy setup sequences with generic variable identifiers.
* **Comparison to Manual Suite (101 tests):** The manual test suite remains superior in Test Strength (100%) and mutation detection on `Board` (83%), because manual assertions validate functional game rules. However, EvoSuite surpasses the manual suite in line coverage (82% vs. 76%) and `Cell` mutation coverage (88% vs. 74%) by exhaustively testing parameter extremes.

---

# Phase 2: Fuzzing

The `fuzzer.py` script follows the architectural pattern described in *The Fuzzing Book*, separating generation from execution:

* **`Fuzzer`** handles input generation. `RandomFuzzer.fuzz()` returns a single string containing a sequence of move keys, separated by newlines, ending with `q`.
* **`Runner`** handles process execution. `CLIRunner` executes `java -ea -cp ./target/classes ar.edu.unrc.game2048.MainCLI` as a subprocess, streams the input through `stdin` (enforcing a 10-second timeout), and classifies the outcome:
  * **PASS:** Process exits with code 0 and an empty `stderr`.
  * **FAIL:** Non-zero exit code or content detected on `stderr` (e.g., uncaught exceptions or `AssertionError` triggers).
  * **UNRESOLVED:** Execution exceeds the timeout threshold.



`main()` loops through this execution cycle for 20 trials, logs the input and result for each run, and prints an aggregated summary.

## Fuzz Function Implementation

The `fuzz(self) -> str` method returns a formatted input string containing a move sequence for the 2048 CLI.

The implementation relies on `self.min_length` and `self.max_length` to dynamically determine the sequence size, selecting keys uniformly from `KEYS`:

```python
def fuzz(self) -> str:
    result = ''
    size = random.randrange(self.min_length, self.max_length)
    for _ in range(0, size):
        result += random.choice(KEYS) + '\n'
    result = result + QUIT + '\n'
    return result

```

The method initializes an empty string, determines sequence length via `random.randrange`, appends random direction keys followed by `\n`, and appends the `QUIT` (`'q\n'`) command to guarantee clean process termination.

### Fuzzer Execution Results

Running the baseline configuration in `main()` (1000 to 50000 moves, 20 trials) produced: **20 PASS, 0 FAIL, 0 UNRESOLVED**. The game consistently terminated with exit code 0 and produced no output on `stderr`. A larger 20,000-trial run with seed 42 is reported in the appendix.

To observe how game depth varies with input size, additional experiments were conducted tracking maximum tile values and scores:

| Moves per Input | Trials | Outcome | Reached *Game Over* | Max Tile | Median Tile | Max Score |
| --- | --- | --- | --- | --- | --- | --- |
| 10 – 50 | 50 | 50 PASS | 0 | 32 | 16 | 268 |
| 500 – 2000 | 30 | 30 PASS | 30 | 256 | 128 | 3316 |

Short input sequences only explore early game states, never filling the board or reaching *Game Over*. Long sequences reliably reach *Game Over* before reaching 2048; therefore, the winning condition (`isWinningBoard()`) is not exercised by purely random moves. This confirms that the 1000–50000 range in `main()` ensures game completion across all runs, even though excess commands sent after *Game Over* are ignored by the CLI loop.

---

## Invariant Integration (`repOK()` with `-ea`)

We inserted `assert board.repOK() : "Invariant violated: Board state is invalid!";` into `MainCLI.play()` immediately after processing each move. The fuzzer runner executes with the `-ea` JVM argument to ensure assertions are evaluated. `Board.repOK()` verifies positive size, non-negative scores, a non-null `size × size` matrix, and that all containing `Cell` objects satisfy their own invariants (value is either 0 or a power of two greater than 1).

Across 20 trials with the default configuration (1000–50000 moves), 100 short trials (10–50 moves), and 30 medium trials (500–2000 moves), all runs resulted in **PASS**. No assertion errors were triggered.

**Bugs Found:** None. There is no reproducible failing input to report.

**Technical Analysis:**

* Invariants improve fuzzer sensitivity: without `repOK()`, subtle corruptions (such as a cell taking a value of `3` or a negative score) would go unnoticed if the application did not crash. The assertions confirmed that the structural invariants held across all reached states.
* Representation invariants check structural integrity, not functional game semantics. A bug that merges tiles incorrectly (e.g., merging `[2, 2, 2, 2]` into `[8, 0, 0, 0]` instead of `[4, 4, 0, 0]`) or computes score increments incorrectly would still leave the board in a structurally valid state, evading `repOK()`.
* Because `new Board()` defaults to `AddTileDeterministic` (spawning a `2` at the first empty index), the game executed by the fuzzer runs deterministically without generating random `4` tiles, slightly reducing state space diversity.

---

## Reflections: Evaluating Testing Technique Effectiveness

For the domain layer of this application, **EvoSuite was the most effective automated technique**: it delivered the highest line and branch coverage (82% / 80%), the highest automated mutation score (74%), and left the lowest number of surviving mutants (40) across only 83 tests. Its search guidance successfully reached defensive branches and `AddRandomTile`, which random generation missed.

However, automated tools do not match the oracle precision of the **manual test suite**. With 101 tests, the manual suite achieved 75% mutation coverage and 100% test strength, verifying specific mathematical and game transition rules rather than freezing current program output. Automated suites serve best as high-coverage regression nets.

**Randoop** generated the largest suite (1243 tests) while achieving the lowest coverage (71% line, 62% mutation). While its assertions are strict on the paths it covers (95% test strength), purely random generation struggled to explore constrained execution branches.

The **CLI Fuzzer** is uniquely complementary: it is the only technique that exercises `MainCLI` (which sits at 0% across all unit test suites) and validates end-to-end program execution. Its primary limitation lies in oracle strength: without differential testing or reference models, it relies strictly on crashes and `repOK()` assertion checks. Furthermore, purely random input generation cannot navigate through the state space toward deep game milestones such as the 2048 winning tile.

**Conclusion:** A multi-layered strategy provides the highest assurance: EvoSuite quickly builds baseline structural branch coverage, manual unit testing checks domain correctness through semantic oracles, and CLI fuzzing with `repOK()` assertions checks end-to-end structural integrity. The 20,000-run campaign below found no crashes or invariant violations, but it does not validate merge/score correctness or measure coverage.

---

## Appendix: 20,000 fuzzing executions with seed 42

We used the project's `fuzzer.py` to run 20,000 games with assertions enabled
and seed 42. For each game, the fuzzer generated a sequence of 1,000 to 49,999
random moves. We used this command from the repository root:

```bash
mvn compile && python3 fuzzer.py --trials 20000 --seed 42
```

| Result | Executions |
| --- | ---: |
| PASS | 20,000 |
| FAIL | 0 |
| UNRESOLVED | 0 |

All executions returned exit code 0, without errors on `stderr` or timeouts.
Every game printed `Seed: 42`. All 20,000 games reached Game Over, and none
displayed the message for reaching 2048.

Since we ran with `-ea`, `board.repOK()` was checked after each processed
move, and no assertion failed. We did not find a crash or an invariant
violation in these runs. This does not mean the game is completely correct:
the fuzzer does not check whether merges or scores are right, and we did not
measure coverage.

The seed controls the game's tile generation, not the fuzzer's random move
sequences. Running the command again uses seed 42 for the game but will not
necessarily generate the same moves. We also did not run these cases without
assertions or with other game seeds.