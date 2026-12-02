package ar.edu.unrc.game2048;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

public class AddRandomTileTest {

    @Test
    public void sameSeedProducesSameGame() {
        Board first = new Board(4, new AddRandomTile(2024L));
        Board second = new Board(4, new AddRandomTile(2024L));

        assertEquals(first, second);
        assertTrue(first.repOK());

        first.moveLeft();
        second.moveLeft();
        assertEquals(first, second);

        first.moveUp();
        second.moveUp();
        assertEquals(first, second);

        first.moveRight();
        second.moveRight();
        assertEquals(first, second);

        first.moveDown();
        second.moveDown();
        assertEquals(first, second);
    }

    @Test
    public void rejectsNullRandom() {
        assertThrows(IllegalArgumentException.class,
                () -> new AddRandomTile((Random) null));
    }

}
