package com.failprooftech.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Builds SameGame boards that are guaranteed to be fully solvable.
 * <p>
 * Boards are constructed in reverse removal order: each column is filled from the
 * bottom up with vertically connected runs of at least two same-colored blocks.
 * Every run is a valid removal group, so the board can always be cleared by
 * removing runs (possibly merged with neighbors of the same color).
 * </p>
 */
public final class SolvableBoardBuilder
{

    private static final int MIN_RUN_LENGTH = 2;
    private static final int MAX_RUN_LENGTH = 5;

    /**
     * Prevents instantiation of this utility class.
     */
    private SolvableBoardBuilder()
    {
    }

    /**
     * Builds a random-looking but guaranteed-solvable board.
     *
     * @param settings game settings defining dimensions and color count
     * @param random   random source for colors, run lengths, and column order
     * @return a fully populated solvable board
     */
    public static Board build(GameSettings settings, Random random)
    {
        int width = settings.boardWidth();
        int height = settings.boardHeight();
        int numColors = settings.numColors();
        Board board = new Board(width, height, numColors);

        // Fill columns in shuffled order so adjacent columns do not look identical.
        List<Integer> columnOrder = new ArrayList<>(width);
        for (int x = 0; x < width; x++)
        {
            columnOrder.add(x);
        }
        Collections.shuffle(columnOrder, random);

        for (int x : columnOrder)
        {
            fillColumn(board, x, height, numColors, random);
        }

        mergeSingletons(board, numColors, random);
        return board;
    }

    /**
     * Fills a single column from bottom to top with vertically connected color runs.
     *
     * @param board     the board being built
     * @param x         column index
     * @param height    board height
     * @param numColors number of tile colors
     * @param random    random source
     */
    private static void fillColumn(Board board, int x, int height, int numColors, Random random)
    {
        int y = height - 1;
        while (y >= 0)
        {
            int spaceRemaining = y + 1;
            int runLength = chooseRunLength(spaceRemaining, random);
            int color = random.nextInt(numColors);

            for (int i = 0; i < runLength; i++)
            {
                board.set(x, y - i, color);
            }
            y -= runLength;
        }
    }

    /**
     * Chooses a run length that keeps at least {@link #MIN_RUN_LENGTH} blocks per group
     * when possible, or consumes all remaining space in the column.
     *
     * @param spaceRemaining empty cells left in the column segment
     * @param random         random source
     * @return run length to use (at least 1, at most {@code spaceRemaining})
     */
    private static int chooseRunLength(int spaceRemaining, Random random)
    {
        if (spaceRemaining <= MIN_RUN_LENGTH)
        {
            return spaceRemaining;
        }

        int maxRun = Math.min(MAX_RUN_LENGTH, spaceRemaining);
        // Prefer runs of 2+ so each segment starts as a removable group.
        return MIN_RUN_LENGTH + random.nextInt(maxRun - MIN_RUN_LENGTH + 1);
    }

    /**
     * Eliminates isolated single blocks by matching an orthogonally adjacent color.
     * <p>
     * A singleton can appear when column height is odd relative to chosen run lengths.
     * Extending it to match a neighbor guarantees a group of at least two.
     * </p>
     *
     * @param board     the board to fix
     * @param numColors number of tile colors (fallback when no neighbor exists)
     * @param random    random source for fallback color
     */
    private static void mergeSingletons(Board board, int numColors, Random random)
    {
        for (int y = 0; y < board.height(); y++)
        {
            for (int x = 0; x < board.width(); x++)
            {
                if (!isSingleton(board, x, y))
                {
                    continue;
                }

                int neighborColor = findNeighborColor(board, x, y);
                if (neighborColor == Board.EMPTY)
                {
                    neighborColor = random.nextInt(numColors);
                }
                board.set(x, y, neighborColor);
            }
        }
    }

    /**
     * Returns whether the cell at {@code (x, y)} is a single block with no same-color
     * orthogonal neighbors.
     *
     * @param board the board
     * @param x     column index
     * @param y     row index
     * @return {@code true} if the cell is an isolated block
     */
    private static boolean isSingleton(Board board, int x, int y)
    {
        int color = board.get(x, y);
        if (color == Board.EMPTY)
        {
            return false;
        }

        int[][] deltas = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : deltas)
        {
            int nx = x + d[0];
            int ny = y + d[1];
            if (nx >= 0 && nx < board.width() && ny >= 0 && ny < board.height()
                    && board.get(nx, ny) == color)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Finds the color of the first filled orthogonal neighbor, if any.
     *
     * @param board the board
     * @param x     column index
     * @param y     row index
     * @return neighbor color, or {@link Board#EMPTY} if none found
     */
    private static int findNeighborColor(Board board, int x, int y)
    {
        int[][] deltas = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : deltas)
        {
            int nx = x + d[0];
            int ny = y + d[1];
            if (nx >= 0 && nx < board.width() && ny >= 0 && ny < board.height())
            {
                int color = board.get(nx, ny);
                if (color != Board.EMPTY)
                {
                    return color;
                }
            }
        }
        return Board.EMPTY;
    }
}
