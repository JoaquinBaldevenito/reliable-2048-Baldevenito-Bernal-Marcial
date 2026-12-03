"""
Fuzzer for the Reliable 2048 CLI.

Structure follows the Fuzzing Book (Zeller et al.):
  https://www.fuzzingbook.org/

A Fuzzer generates inputs; a Runner executes the program under test and
classifies the outcome.  The two are kept separate so that different fuzzers
can be combined with the same runner, and vice-versa.
"""

import argparse
import random
import subprocess
from typing import Tuple

# ---------------------------------------------------------------------------
# Outcome constants  (mirrors the Fuzzing Book convention)
# ---------------------------------------------------------------------------

PASS = "PASS"       # program exited normally, no errors reported
FAIL = "FAIL"       # program signalled a bug (non-zero exit, assertion error)
UNRESOLVED = "UNRESOLVED"  # e.g. timeout or unexpected error in the runner

# ---------------------------------------------------------------------------
# Valid input alphabet
# ---------------------------------------------------------------------------

KEYS = ['a', 's', 'w', 'd']   # left, down, up, right
QUIT = 'q'                     # graceful exit

# ---------------------------------------------------------------------------
# Runner
# ---------------------------------------------------------------------------

class Runner:
    """Runs the program under test and returns (output, outcome)."""

    def run(self, inp: str) -> Tuple[subprocess.CompletedProcess, str]:
        raise NotImplementedError


class CLIRunner(Runner):
    """
    Runs the 2048 CLI as a subprocess, feeding `inp` to its stdin.

    Returns a (CompletedProcess, outcome) pair where outcome is one of
    PASS, FAIL, or UNRESOLVED.
    """

    COMMAND = ['java', '-ea', '-cp', './target/classes', 'ar.edu.unrc.game2048.MainCLI']
    TIMEOUT = 10  # seconds

    def run(self, inp: str) -> Tuple[subprocess.CompletedProcess, str]:
        try:
            result = subprocess.run(
                self.COMMAND,
                input=inp,
                capture_output=True,
                text=True,
                timeout=self.TIMEOUT
            )
        except subprocess.TimeoutExpired:
            return None, UNRESOLVED

        if result.returncode != 0 or result.stderr:
            return result, FAIL

        return result, PASS


# ---------------------------------------------------------------------------
# Fuzzer base class
# ---------------------------------------------------------------------------

class Fuzzer:
    """Base class: subclasses implement fuzz() to produce one input string."""

    def fuzz(self) -> str:
        """Return a single fuzzed input string."""
        raise NotImplementedError

    def run(self, runner: Runner) -> Tuple[subprocess.CompletedProcess, str]:
        """Fuzz once and run the result through *runner*."""
        return runner.run(self.fuzz())

    def runs(self, runner: Runner, trials: int = 10):
        """Fuzz *trials* times and return a list of (result, outcome) pairs."""
        return [self.run(runner) for _ in range(trials)]


# ---------------------------------------------------------------------------
# RandomFuzzer
# ---------------------------------------------------------------------------

class RandomFuzzer(Fuzzer):
    """
    Generates a random sequence of game moves followed by a quit command.

    Parameters
    ----------
    min_length : int
        Minimum number of move keys in the sequence.
    max_length : int
        Maximum number of move keys in the sequence.
    """

    def __init__(self, min_length: int = 500, max_length: int = 2000):
        self.min_length = min_length
        self.max_length = max_length

    def fuzz(self) -> str:
        """
        TODO: Implement this method.

        Return a string representing a sequence of moves for the 2048 CLI.
        Each key must be on its own line (followed by '\\n').
        The sequence must end with the quit key ('q') on its own line.

        Use `self.min_length` and `self.max_length` to decide how many moves
        to generate, and pick keys randomly from the KEYS list.

        Example output for a sequence of 3 moves:
            'w\\na\\nd\\nq\\n'
        """
        
        result = ''
        
        size = random.randrange(self.min_length,self.max_length)
        
        for _ in range(0,size):
            result += random.choice(KEYS) + '\n'
        
        result = result + QUIT + '\n'
        
        return result
    

# ---------------------------------------------------------------------------
# Main: run the fuzzer and report results
# ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(description="Run random 2048 CLI tests.")
    parser.add_argument("--trials", type=int, default=20,
                        help="number of move sequences (default: 20)")
    parser.add_argument("--seed", type=int, help="seed passed to the Java game")
    args = parser.parse_args()
    if args.trials < 1:
        parser.error("--trials must be positive")
    if args.seed is not None and not -(2 ** 63) <= args.seed < 2 ** 63:
        parser.error("--seed must fit in a Java long")

    runner = CLIRunner()
    if args.seed is not None:
        runner.COMMAND = runner.COMMAND + ["--seed", str(args.seed)]
    fuzzer = RandomFuzzer(min_length=1000, max_length=50000)
    trials = args.trials
    outcomes = {PASS: 0, FAIL: 0, UNRESOLVED: 0}

    print(f"Running {trials} fuzzing trials...\n")

    for i in range(trials):
        inp = fuzzer.fuzz()
        result, outcome = runner.run(inp)

        outcomes[outcome] += 1

        print(f"--- Trial {i + 1:>3} | {outcome} ---")
        print(f"Input : {inp.replace(chr(10), ' ').strip()}")

        if result is not None:
            print(f"Exit  : {result.returncode}")
            if result.stdout:
                print(f"Output: {result.stdout.strip()}")
            if result.stderr:
                print(f"Stderr: {result.stderr.strip()}")

        print()

    print("=" * 50)
    print("Summary:")
    for outcome, count in outcomes.items():
        print(f"  {outcome:<12}: {count}/{trials}")


if __name__ == "__main__":
    main()
