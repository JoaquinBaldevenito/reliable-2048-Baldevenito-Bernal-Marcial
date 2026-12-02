package ar.edu.unrc.game2048;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import randoop.CheckRep;

/**
 * Represents the 2048 game board.
 * The board is a square grid of Cells, typically 4x4.
 *
 * Representation Invariants:
 * - grid is a non-null square matrix (rows == cols)
 * - all cells in the grid are non-null (they may be EMPTY)
 * - all cell values are valid per Cell invariants
 * - the board is always in a valid game state
 *
 * Thread-safety: This class is not thread-safe.
 */
public class Board {

    /**
     * Board default number of rows/columns (4 x 4)
     */
    public static final int DEFAULT_SIZE = 4;

    /**
     * Default winning value: when board contains this value, the player wins (2048)
     */
    public static final int WINNING_VALUE = 2048;

    /**
     * Board size (i.e., number of rows and columns). Must be > 0.
     */
    private final int size;

    /**
     * Contents of the board: a 2D array of Cells. grid[row][col] represents the
     * cell at (row, col).
     */
    private final Cell[][] grid;

    /**
     * Game accumulated score.
     */
    private int score;

    /**
     * The strategy used to spawn new tiles on the board.
     */
    private final AddTileStrategy spawner;

    /**
     * Creates a new board of the default size (4x4) with two random tiles.
     */
    public Board() {
        this(DEFAULT_SIZE);
    }

    /**
     * Creates a new board of the specified size using a deterministic tile spawner.
     *
     * @param size the board size (must be > 0)
     * @throws IllegalArgumentException if size <= 0
     */
    public Board(int size) {
        // Deterministic for randoop testing (no flaky test)
        this(size, new AddTileDeterministic()); 
    }

    /**
     * Creates a new board of the specified size with two random tiles.
     *
     * @param size the board size (must be > 0)
     * @param spawner the strategy used to spawn tiles (e.g., AddRandomTile or AddTileDeterministic)
     * @throws IllegalArgumentException if size <= 0
     */
    public Board(int size, AddTileStrategy spawner) {
        if (size <= 0) {
            throw new IllegalArgumentException("Board size must be positive: " + size);
        }
        this.size = size;
        this.grid = new Cell[size][size];
        this.score = 0;
        this.spawner = spawner;
        initializeEmpty();
        addRandomTile();
        addRandomTile();
    }

    /**
     * Creates a default-size board from a string of comma-separated values.
     *
     * @param values the values for the 4x4 board, for example "[0,2,0,...]"
     * @throws IllegalArgumentException if the string is malformed or contains
     *                                  an invalid cell value
     */
    public Board(String values) {
        this(values, new AddTileDeterministic());
    }

    /**
     * Creates a default-size board from a string of comma-separated values using
     * the given tile spawner.
     *
     * @param values the values for the 4x4 board, for example "[0,2,0,...]"
     * @param spawner the strategy used to spawn tiles after moves
     * @throws IllegalArgumentException if the string is malformed or contains
     *                                  an invalid cell value
     */
    public Board(String values, AddTileStrategy spawner) {
        int[] cellValues = parseInitialBoard(values);
        this.size = DEFAULT_SIZE;
        this.grid = new Cell[size][size];
        this.score = 0;
        this.spawner = spawner;
        validateInitialBoard(fillGrid(cellValues));
    }

    /**
     * Parses and validates all the cells of an initial board string.
     *
     * @param values board string containing exactly 16 comma-separated values
     * @return the 16 validated cell values in row-major order
     * @throws IllegalArgumentException if the string is malformed or contains
     *                                  an invalid cell value
     */
    private static int[] parseInitialBoard(String values) {
        String[] tokens = splitInitialBoard(values);
        int[] cellValues = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            cellValues[i] = parseCellValue(tokens[i], i);
        }
        return cellValues;
    }

    /**
     * Validates the bracketed board format and separates its cell values.
     *
     * @param values board string containing exactly 16 comma-separated values
     * @return the cell value tokens in row-major order
     * @throws IllegalArgumentException if the string is null, lacks brackets,
     *                                  or does not contain exactly 16 values
     */
    private static String[] splitInitialBoard(String values) {
        if (values == null) {
            throw new IllegalArgumentException("Initial board cannot be null");
        }
        if (!values.startsWith("[") || !values.endsWith("]")) {
            throw new IllegalArgumentException("Initial board must be enclosed in brackets");
        }
        String[] tokens = values.substring(1, values.length() - 1).split(",", -1);
        if (tokens.length != DEFAULT_SIZE * DEFAULT_SIZE) {
            throw new IllegalArgumentException(
                    "Initial board must contain exactly " + (DEFAULT_SIZE * DEFAULT_SIZE) + " cells");
        }
        return tokens;
    }

    /**
     * Converts and validates one cell value from the initial board string.
     *
     * @param value the text for one cell
     * @param index the zero-based cell index, used in validation messages
     * @return the parsed cell value
     * @throws IllegalArgumentException if the token is not a canonical
     *                                  non-negative integer, is too large to
     *                                  represent as an int, or is not 0 or a
     *                                  power of two below the winning value
     */
    private static int parseCellValue(String value, int index) {
        String token = value.trim();
        int parsed = parseDecimal(token, index);
        validateCellValue(parsed, token, index);
        return parsed;
    }

    /**
     * Parses a cell token as a non-negative decimal integer.
     *
     * @param token the trimmed cell text
     * @param index the zero-based cell index, used in validation messages
     * @return the parsed integer
     * @throws IllegalArgumentException if the token is not numeric or does not
     *                                  fit in an int
     */
    private static int parseDecimal(String token, int index) {
        if (!token.matches("\\d+")) {
            throw new IllegalArgumentException("Invalid cell value at index " + index + ": " + token);
        }
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Cell value is too large at index " + index, exception);
        }
    }

    /**
     * Checks that a parsed value is a canonical, valid cell value.
     *
     * @param value the parsed cell value
     * @param token the original trimmed cell text
     * @param index the zero-based cell index, used in validation messages
     * @throws IllegalArgumentException if the token is not canonical or the
     *                                  value is not a valid tile
     */
    private static void validateCellValue(int value, String token, int index) {
        boolean canonical = token.equals(Integer.toString(value));
        if (!canonical || !isValidTile(value)) {
            throw new IllegalArgumentException("Invalid cell value at index " + index + ": " + token);
        }
    }

    /**
     * Checks whether a value is valid for a cell: empty or a power of two
     * below the winning value.
     *
     * @param value the value to check
     * @return true if the value is 0 or a power of two in [2, WINNING_VALUE)
     */
    private static boolean isValidTile(int value) {
        return value == 0
                || (value >= 2 && value < WINNING_VALUE && (value & (value - 1)) == 0);
    }

    /**
     * Fills the grid with the given cell values.
     *
     * @param values the cell values in row-major order
     * @return the number of non-empty cells
     */
    private int fillGrid(int[] values) {
        int occupiedCells = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] != 0) {
                occupiedCells++;
            }
            grid[i / size][i % size] = new Cell(values[i]);
        }
        return occupiedCells;
    }

    /**
     * Checks the game-state rules for a newly provided initial board.
     *
     * @param occupiedCells number of cells containing a non-zero tile
     * @throws IllegalArgumentException if fewer than two tiles are present, or
     *                                  the board is already won or lost
     */
    private void validateInitialBoard(int occupiedCells) {
        if (occupiedCells < 2) {
            throw new IllegalArgumentException("Initial board must contain at least two tiles");
        }
        if (isWinningBoard()) {
            throw new IllegalArgumentException("Initial board cannot already be a winning board");
        }
        if (isLosingBoard()) {
            throw new IllegalArgumentException("Initial board cannot already be a losing board");
        }
    }

    /**
     * Copy constructor - creates a deep copy of another board.
     *
     * @param other the board to copy
     */
    public Board(Board other) {
        this.size = other.size;
        this.grid = new Cell[size][size];
        this.score = other.score;
        this.spawner = other.spawner;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                this.grid[r][c] = other.grid[r][c];
            }
        }
    }

    /**
     * Initializes the board with all EMPTY cells.
     */
    private void initializeEmpty() {
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                grid[r][c] = Cell.EMPTY;
            }
        }
    }

    /**
     * Gets the board size (number of rows/columns).
     *
     * @return the board size
     */
    public int getSize() {
        return size;
    }

    /**
     * Gets the current score.
     *
     * @return the score
     */
    public int getScore() {
        return score;
    }

    /**
     * Gets the cell at the specified position.
     *
     * @param row the row index (0-based)
     * @param col the column index (0-based)
     * @return the cell at the specified position
     * @throws IndexOutOfBoundsException if row or col is out of bounds
     */
    public Cell getCell(int row, int col) {
        validatePosition(row, col);
        return grid[row][col];
    }

    /**
     * Sets a cell at the specified position.
     *
     * @param row  the row index (0-based)
     * @param col  the column index (0-based)
     * @param cell the cell to set (must not be null)
     * @throws IndexOutOfBoundsException if row or col is out of bounds
     * @throws IllegalArgumentException  if cell is null
     */
    public void setCell(int row, int col, Cell cell) {
        validatePosition(row, col);
        if (cell == null) {
            throw new IllegalArgumentException("Cell cannot be null");
        }
        grid[row][col] = cell;
    }

    /**
     * Validates that a position is within bounds.
     *
     * @param row the row index
     * @param col the column index
     * @throws IndexOutOfBoundsException if the position is out of bounds
     */
    private void validatePosition(int row, int col) {
        if (row < 0 || row >= size || col < 0 || col >= size) {
            throw new IndexOutOfBoundsException(
                    String.format("Position (%d, %d) is out of bounds for board size %d",
                            row, col, size));
        }
    }

    /**
     * Gets all empty cells on the board.
     *
     * @return a set of positions of all empty cells
     */
    public Set<Position> getEmptyPositions() {
        Set<Position> empty = new HashSet<>();
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (grid[r][c].isEmpty()) {
                    empty.add(new Position(r, c));
                }
            }
        }
        return empty;
    }

    /**
     * Checks if the board has any empty cells.
     *
     * @return true if there is at least one empty cell
     */
    public boolean hasEmptyCells() {
        return !getEmptyPositions().isEmpty();
    }

    /**
     * Checks if the board is in a winning state.
     * A board is winning if it contains a cell with the WINNING_VALUE (2048).
     *
     * @return true if the board contains 2048
     */
    public boolean isWinningBoard() {
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (grid[r][c].getValue() == WINNING_VALUE) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks if the board is in a losing state (game over).
     * A board is losing if there are no empty cells AND no adjacent cells
     * (horizontal or vertical) can be merged.
     *
     * @return true if the game is over and the player has lost
     */
    public boolean isLosingBoard() {
        if (hasEmptyCells()) {
            return false;
        }

        // Check for possible merges
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                Cell current = grid[r][c];
                // Check right neighbor
                if (c + 1 < size && current.canMergeWith(grid[r][c + 1])) {
                    return false;
                }
                // Check down neighbor
                if (r + 1 < size && current.canMergeWith(grid[r + 1][c])) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Checks if the board is full (no empty cells).
     *
     * @return true if there are no empty cells
     */
    public boolean isFull() {
        return !hasEmptyCells();
    }

    /**
     * Moves all tiles left.
     *
     * @return true if the board changed, false otherwise
     */
    public boolean moveLeft() {
        return applyMove(Direction.LEFT);
    }

    /**
     * Moves all tiles right.
     *
     * @return true if the board changed, false otherwise
     */
    public boolean moveRight() {
        return applyMove(Direction.RIGHT);
    }

    /**
     * Moves all tiles Up.
     *
     * @return true if the board changed, false otherwise
     */
    public boolean moveUp() {
        return applyMove(Direction.UP);
    }

    /**
     * Moves all tiles Down.
     *
     * @return true if the board changed, false otherwise
     */
    public boolean moveDown() {
        return applyMove(Direction.DOWN);
    }

    /**
     * Applies a move in the specified direction, updating the board and score if
     * the move changes the board state.
     * 
     * @param dir The direction to move (UP, DOWN, LEFT, RIGHT).
     * @return true if the board changed as a result of the move, false otherwise.
     */
    private boolean applyMove(Direction dir) {
        Movement.MoveResult result = Movement.move(this, dir);
        boolean changed = !result.board.equals(this);
        if (changed) {
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    grid[r][c] = result.board.getCell(r, c);
                }
            }
            this.score += result.scoreDelta;
            addRandomTile();
        }
        return changed;
    }

    // ==================== RANDOM TILE ADDITION (PRIVATE) ====================

    /**
     * Adds a random tile (2 or 4) to a random empty cell.
     * This method is private to maintain encapsulation - tiles are only added
     * during initialization or after successful moves.
     *
     * @return true if a tile was added, false if the board was full
     */
    private boolean addRandomTile() {
        return this.spawner.addTile(this.grid, getEmptyPositions());
    }

    // ==================== UTILITY METHODS ====================

    /**
     * Checks if this board is structurally identical to another.
     * Uses deep equality including score.
     *
     * @param o the object to compare
     * @return true if the boards are identical
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Board board = (Board) o;
        return size == board.size &&
                score == board.score &&
                Arrays.deepEquals(grid, board.grid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(size, Arrays.deepHashCode(grid), score);
    }

    /**
     * Returns a string representation of the board.
     * The board is displayed in a grid format with the current score.
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Score: ").append(score).append("\n");
        for (int r = 0; r < size; r++) {
            sb.append("+");
            for (int c = 0; c < size; c++) {
                sb.append("-----+");
            }
            sb.append("\n|");
            for (int c = 0; c < size; c++) {
                String val = grid[r][c].isEmpty() ? "     " : String.format("%5d", grid[r][c].getValue());
                sb.append(val).append("|");
            }
            sb.append("\n");
        }
        sb.append("+");
        for (int c = 0; c < size; c++) {
            sb.append("-----+");
        }
        sb.append("\n");
        return sb.toString();
    }

    /**
     * Checks the representation invariant of the Board.
     * @return true if the board is in a valid state, false otherwise.
     */
    @CheckRep 
    public boolean repOK() {
        // Validate parameters
        if (this.size <= 0) return false;
        if (this.score < 0) return false;
        if (this.grid == null) return false;
        if (this.grid.length != this.size) return false;

        // Validate Board and Cell
        for (int r = 0; r < this.size; r++) {
            if (this.grid[r] == null) return false;
            if (this.grid[r].length != this.size) return false;
            
            for (int c = 0; c < this.size; c++) {
                Cell cell = this.grid[r][c];
                // Not null Cells and self repOK
                if (cell == null || !cell.repOK()) {
                    return false;
                }
            }
        }
        return true;
    }
    // ==================== INNER CLASSES ====================

    /**
     * Represents a direction on the board.
     */

    public enum Direction {
        UP(1, 0),
        DOWN(-1, 0),
        LEFT(0, 1),
        RIGHT(0, -1);

        public final int dRow;
        public final int dCol;

        // By only putting the direction you have the movement.
        // ej: UP(1,0), moves you +1 row and keeps you in the same collumn.
        Direction(int dRow, int dCol) {
            this.dRow = dRow;
            this.dCol = dCol;
        }
    }

    /**
     * Represents a position on the board.
     */
    public static class Position {
        public final int row;
        public final int col;

        public Position(int row, int col) {
            this.row = row;
            this.col = col;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (o == null || getClass() != o.getClass())
                return false;
            Position position = (Position) o;
            return row == position.row && col == position.col;
        }

        @Override
        public int hashCode() {
            return Objects.hash(row, col);
        }

        @Override
        public String toString() {
            return "(" + row + ", " + col + ")";
        }
    }
}
