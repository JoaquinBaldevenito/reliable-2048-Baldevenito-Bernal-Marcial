package ar.edu.unrc.game2048;

import java.util.Random;
import java.util.Set;

public class AddRandomTile implements AddTileStrategy {
    private static final double TWO_PROBABILITY = 0.9;

    private final Random random;

    /**
     * Creates a random tile spawner with a default seed.
     */
    public AddRandomTile() {
        this(new Random());
    }

    /**
     * Creates a random tile spawner with a fixed seed.
     *
     * @param seed the seed used to make tile generation reproducible
     */
    public AddRandomTile(long seed) {
        this(new Random(seed));
    }

    /**
     * Creates a random tile spawner backed by the given random generator.
     *
     * @param random the random generator to use
     * @throws IllegalArgumentException if random is null
     */
    public AddRandomTile(Random random) {
        if (random == null) {
            throw new IllegalArgumentException("Random cannot be null");
        }
        this.random = random;
    }

    @Override
    public boolean addTile(Cell[][] grid, Set<Board.Position> emptyPositions) {
        if (emptyPositions.isEmpty()) {
            return false;
        }
        int randomIndex = random.nextInt(emptyPositions.size());
        Board.Position pos = emptyPositions.stream().skip(randomIndex).findFirst().get();
        int value = random.nextDouble() < TWO_PROBABILITY ? 2 : 4;
        grid[pos.row][pos.col] = new Cell(value);
        return true;
    }
}
