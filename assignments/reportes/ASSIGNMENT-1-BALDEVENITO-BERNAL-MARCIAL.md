# Assignment 1 Report

**Team:** Joaquín Baldevenito, Emiliano Bernal, Valentín Marcial  
**Project:** Reliable 2048  
**Date:** December 2026

## Summary

Unit tests for `Cell`, `Board`, and `Movement`, found and fixed four
bugs, and refactored duplicated movement logic. All tests pass.

## Tests

Tests were added for every public method of `Cell` and `Board`, plus movement
integration tests.

| Test class | Scope |
| --- | --- |
| `CellTest` | Construction, empty cells, value, merge, equality, hash, `toString` |
| `BoardTest` | Constructors, size, score, cells, empty positions, win/loss, moves |
| `MovementTest` | Left, right, up, and down moves |

## Bugs Found and Fixed

### 1. `moveDown` skipped row 0

- **Problem:** the loop used `row > 0`, so the first row was never processed.
- **Expected:** tiles in row 0 move down normally.
- **Fix:** the movement logic was unified in `Movement`.
- **Regression test:** `MovementTest.testMoveDown`.
- **Commit:** `b8228c0`.

### 2. `Cell` accepted invalid values

- **Problem:** values such as `1`, `3`, or `7` were accepted.
- **Expected:** throw `IllegalArgumentException` for values that are not powers
  of two.
- **Fix:** added validation for `1` and for non-powers of two.
- **Regression tests:** `CellTest.createInvalidCell1`,
  `CellTest.createInvalidNotPowCell`.
- **Commit:** `b8228c0`.

### 3. `isLosingBoard` ignored the last column

- **Problem:** the check used `c + 1 < size - 1`, so columns 2 and 3 were never
  compared.
- **Expected:** a merge in the last column prevents game over.
- **Fix:** changed the condition to `c + 1 < size`.
- **Regression test:** `BoardTest.isLosingBoardFalseWhenRightmostPairCanMerge`.
- **Commit:** `6555044`.

### 4. `canMergeWith(null)` threw `NullPointerException`

- **Problem:** the method accessed `other.value` without checking for `null`.
- **Expected:** return `false`.
- **Fix:** added a `null` check and prevented self-merge.
- **Regression test:** `CellTest.cellcanMergeWithNull`.
- **Commit:** `4a7e332`.

## Design Problem and Refactor

`moveLeft`, `moveRight`, `moveUp`, and `moveDown` duplicated the same algorithm
four times. This caused the `moveDown` bug and made future changes risky.

The logic was extracted into `Movement.move(board, direction)`. `Board` now
delegates all four moves to `applyMove`, which updates the grid, score, and new
tile in one place. The public API did not change.

- **Commit:** `b8228c0`.
- **Acceptance:** all tests pass after the refactor.

## Verification

After every fix and after the refactor, the full test suite passed. No
regressions were found.

## Conclusion

Assignment 1 produced a working unit test suite, four bug fixes, and a simpler
movement implementation.
