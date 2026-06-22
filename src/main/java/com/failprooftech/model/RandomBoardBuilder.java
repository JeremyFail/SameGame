package com.failprooftech.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Builds boards using difficulty-specific fill strategies.
 * <p>
 * Easy biases toward matching already-placed neighbors (soft clusters). Normal fills
 * uniformly at random. Hard biases away from matching neighbors (more scattered tiles).
 * A light post-fill shuffle and playability check apply to all difficulties.
 * </p>
 */
public final class RandomBoardBuilder
{

    private static final int MAX_ATTEMPTS = 60;

    /** Prevents instantiation of this utility class. */
    private RandomBoardBuilder()
    {
    }

    /**
     * Builds a board for the configured generation difficulty.
     *
     * @param settings game settings
     * @param random   random source
     * @return a playable board suited to the active difficulty
     */
    public static Board build(GameSettings settings, Random random)
    {
        GameSettings.GenerationDifficulty difficulty = settings.generationDifficulty();
        int width = settings.boardWidth();
        int height = settings.boardHeight();
        int numColors = settings.numColors();
        int swaps = swapCount(settings, difficulty);

        // Retry fill-and-shuffle until a playable board is produced.
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++)
        {
            Board board = fillBoard(width, height, numColors, random, difficulty, settings);
            shuffleBoard(board, random, swaps);
            if (board.hasAnyMove())
            {
                return board;
            }
        }

        // Last resort: return whatever was built on the final attempt.
        Board board = fillBoard(width, height, numColors, random, difficulty, settings);
        shuffleBoard(board, random, swaps);
        return board;
    }

    /**
     * Fills an empty board cell-by-cell using the difficulty-specific color picker.
     *
     * @param width      board width
     * @param height     board height
     * @param numColors  number of tile colors
     * @param random     random source
     * @param difficulty generation difficulty
     * @param settings   game settings (for randomness tuning)
     * @return the filled board
     */
    private static Board fillBoard(int width, int height, int numColors, Random random,
                                   GameSettings.GenerationDifficulty difficulty,
                                   GameSettings settings)
    {
        Board board = new Board(width, height, numColors);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                board.set(x, y, pickColor(board, x, y, numColors, random, difficulty, settings));
            }
        }
        return board;
    }

    /**
     * Chooses a tile color for the given cell based on already-placed neighbors.
     *
     * @param board      partially filled board
     * @param x          column index
     * @param y          row index
     * @param numColors  number of tile colors
     * @param random     random source
     * @param difficulty generation difficulty
     * @param settings   game settings (for randomness tuning)
     * @return the chosen color index
     */
    private static int pickColor(Board board, int x, int y, int numColors, Random random,
                                 GameSettings.GenerationDifficulty difficulty,
                                 GameSettings settings)
    {
        List<Integer> neighborColors = neighborColors(board, x, y);
        if (neighborColors.isEmpty())
        {
            return random.nextInt(numColors);
        }

        return switch (difficulty)
        {
            case EASY -> pickEasyColor(neighborColors, numColors, random, settings);
            case HARD -> pickHardColor(neighborColors, numColors, random, settings);
            default -> random.nextInt(numColors);
        };
    }

    /**
     * Returns colors of already-filled left and top neighbors.
     *
     * @param board the partially filled board
     * @param x     column index
     * @param y     row index
     * @return neighbor colors (empty if none exist yet)
     */
    private static List<Integer> neighborColors(Board board, int x, int y)
    {
        List<Integer> neighbors = new ArrayList<>(2);
        if (x > 0)
        {
            neighbors.add(board.get(x - 1, y));
        }
        if (y > 0)
        {
            neighbors.add(board.get(x, y - 1));
        }
        return neighbors;
    }

    /**
     * Easy: often copy a neighbor color so pairs and small clusters form naturally.
     *
     * @param neighborColors colors of already-placed neighbors
     * @param numColors      number of tile colors
     * @param random         random source
     * @param settings       game settings (for randomness tuning)
     * @return the chosen color index
     */
    private static int pickEasyColor(List<Integer> neighborColors, int numColors, Random random,
                                     GameSettings settings)
    {
        if (random.nextDouble() < easyNeighborMatchChance(settings))
        {
            return neighborColors.get(random.nextInt(neighborColors.size()));
        }
        return random.nextInt(numColors);
    }

    /**
     * Hard: often avoid neighbor colors so identical tiles are less adjacent.
     *
     * @param neighborColors colors of already-placed neighbors
     * @param numColors      number of tile colors
     * @param random         random source
     * @param settings       game settings (for randomness tuning)
     * @return the chosen color index
     */
    private static int pickHardColor(List<Integer> neighborColors, int numColors, Random random,
                                     GameSettings settings)
    {
        if (random.nextDouble() < hardNeighborAvoidChance(settings))
        {
            List<Integer> alternatives = new ArrayList<>();
            for (int color = 0; color < numColors; color++)
            {
                if (!neighborColors.contains(color))
                {
                    alternatives.add(color);
                }
            }
            if (!alternatives.isEmpty())
            {
                return alternatives.get(random.nextInt(alternatives.size()));
            }
        }
        return random.nextInt(numColors);
    }

    /**
     * Match-neighbor probability for Easy (randomness 0 → ~50%, 50 → ~62%, 100 → ~74%).
     *
     * @param settings game settings
     * @return probability in the range 0.0–1.0
     */
    private static double easyNeighborMatchChance(GameSettings settings)
    {
        return 0.50 + settings.randomness() * 0.0024;
    }

    /**
     * Avoid-neighbor probability for Hard (randomness 0 → ~38%, 50 → ~50%, 100 → ~62%).
     *
     * @param settings game settings
     * @return probability in the range 0.0–1.0
     */
    private static double hardNeighborAvoidChance(GameSettings settings)
    {
        return 0.38 + settings.randomness() * 0.0024;
    }

    /**
     * Randomly swaps tile pairs to break up or soften fill patterns.
     *
     * @param board  the board to shuffle in place
     * @param random random source
     * @param swaps  number of pairwise swaps to perform
     */
    private static void shuffleBoard(Board board, Random random, int swaps)
    {
        int width = board.width();
        int height = board.height();
        for (int i = 0; i < swaps; i++)
        {
            int x1 = random.nextInt(width);
            int y1 = random.nextInt(height);
            int x2 = random.nextInt(width);
            int y2 = random.nextInt(height);
            int temp = board.get(x1, y1);
            board.set(x1, y1, board.get(x2, y2));
            board.set(x2, y2, temp);
        }
    }

    /**
     * Post-fill shuffle intensity - light for Easy so clusters survive, heavier for Hard.
     *
     * @param settings   game settings
     * @param difficulty generation difficulty
     * @return number of pairwise swaps to perform
     */
    private static int swapCount(GameSettings settings, GameSettings.GenerationDifficulty difficulty)
    {
        int cells = settings.boardWidth() * settings.boardHeight();
        double base = switch (difficulty)
        {
            case EASY -> 0.06;
            case MEDIUM -> 0.30;
            case HARD -> 0.45;
        };
        double randomnessScale = 0.55 + settings.randomness() / 100.0;
        return Math.max(2, (int) (cells * base * randomnessScale));
    }
}
