package ar.edu.unrc.game2048;

import java.util.Random;
import java.util.Scanner;

/**
 * Command-line interface for the 2048 game.
 * 
 * This class handles user input and displays the board state.
 * It demonstrates how to use the Board class and its methods.
 */
public class MainCLI {
    private static final String SEED_OPTION = "--seed";

    private final Board board;
    private final Scanner scanner;

    public MainCLI() {
        this(new Random().nextLong());
    }

    public MainCLI(long seed) {
        this.board = new Board(Board.DEFAULT_SIZE, new AddRandomTile(seed));
        this.scanner = new Scanner(System.in);
    }

    public MainCLI(String initialBoard) {
        this(initialBoard, new Random().nextLong());
    }

    public MainCLI(String initialBoard, long seed) {
        this.board = new Board(initialBoard, new AddRandomTile(seed));
        this.scanner = new Scanner(System.in);
    }

    /**
     * Main game loop.
     */
    public void play() {
        System.out.println("=== 2048 Game ===");
        System.out.println("Controls: W(up), S(down), A(left), D(right), Q(quit)");
        System.out.println();
        
        while (true) {
            displayBoard();
            
            if (board.isWinningBoard()) {
                System.out.println("🎉 Congratulations! You reached 2048! 🎉");
                System.out.println("You can continue playing or quit.");
            }
            
            if (board.isLosingBoard()) {
                System.out.println("💀 Game Over! No more moves available. 💀");
                System.out.println("Final score: " + board.getScore());
                break;
            }
            
            System.out.print("Enter move: ");
            String input = scanner.nextLine().trim().toUpperCase();
            
            if (input.equals("Q")) {
                System.out.println("Thanks for playing! Final score: " + board.getScore());
                break;
            }
            
            boolean moved = false;
            switch (input) {
                case "W": moved = board.moveUp(); break;
                case "S": moved = board.moveDown(); break;
                case "A": moved = board.moveLeft(); break;
                case "D": moved = board.moveRight(); break;
                default: 
                    System.out.println("Invalid input! Use W, A, S, D, or Q.");
                    continue;
            }
            
            if (moved) {
                System.out.println("Tile moved!");
            } else {
                System.out.println("No tiles moved. Try a different direction.");
            }
            assert board.repOK() : "Invariant violated: Board state is invalid!";
            System.out.println();
        }
        
        scanner.close();
    }
    
    /**
     * Displays the current board state.
     */
    private void displayBoard() {
        System.out.println(board);
    }
    
    public static void main(String[] args) {
        String initialBoard = null;
        Long requestedSeed = null;

        for (int i = 0; i < args.length; i++) {
            String argument = args[i];
            if (argument.equals(SEED_OPTION)) {
                if (i + 1 >= args.length) {
                    usage("Missing value for --seed");
                    return;
                }
                try {
                    requestedSeed = Long.parseLong(args[++i]);
                } catch (NumberFormatException exception) {
                    usage("Invalid seed: " + args[i]);
                    return;
                }
            } else if (argument.startsWith(SEED_OPTION + "=")) {
                String value = argument.substring(SEED_OPTION.length() + 1);
                try {
                    requestedSeed = Long.parseLong(value);
                } catch (NumberFormatException exception) {
                    usage("Invalid seed: " + value);
                    return;
                }
            } else if (argument.startsWith("--")) {
                usage("Unknown option: " + argument);
                return;
            } else if (initialBoard == null) {
                initialBoard = argument;
            } else {
                usage("Too many arguments");
                return;
            }
        }

        long seed = requestedSeed != null ? requestedSeed : new Random().nextLong();
        System.out.println("Seed: " + seed);

        MainCLI game;
        try {
            game = initialBoard == null ? new MainCLI(seed) : new MainCLI(initialBoard, seed);
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid initial board: " + exception.getMessage());
            System.err.println("Expected format: [0,2,0,...] with a square number of valid cell values.");
            System.exit(2);
            return;
        }
        game.play();
    }

    private static void usage(String message) {
        System.err.println(message);
        System.err.println("Usage: MainCLI [--seed N] [initial-board]");
        System.exit(2);
    }
}
