package com.failprooftech.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Mutable game board for SameGame.
 * <p>
 * Cells are stored in row-major order. {@link #EMPTY} ({@code -1}) represents an
 * empty cell. After a group is removed, gravity pulls blocks down within each
 * column and empty columns are trimmed from the left.
 */
public final class Board
{

    /** Sentinel value indicating an empty cell. */
    public static final int EMPTY = -1;

    private final int width;
    private final int height;
    private final int numColors;
    private final int[] cells;

    /**
     * Creates an empty board with the given dimensions and color count.
     *
     * @param width     the number of columns
     * @param height    the number of rows
     * @param numColors the number of distinct tile colors
     */
    public Board(int width, int height, int numColors)
    {
        this.width = width;
        this.height = height;
        this.numColors = numColors;
        this.cells = new int[width * height];
        Arrays.fill(cells, EMPTY);
    }

    /**
     * Creates a board from an existing cell array.
     *
     * @param width     the number of columns
     * @param height    the number of rows
     * @param numColors the number of distinct tile colors
     * @param cells     the flat cell values in row-major order; copied defensively
     */
    public Board(int width, int height, int numColors, int[] cells)
    {
        this.width = width;
        this.height = height;
        this.numColors = numColors;
        this.cells = Arrays.copyOf(cells, cells.length);
    }

    /**
     * Returns the board width in columns.
     *
     * @return the width
     */
    public int width()
    {
        return width;
    }

    /**
     * Returns the board height in rows.
     *
     * @return the height
     */
    public int height()
    {
        return height;
    }

    /**
     * Returns the number of distinct tile colors configured for this board.
     *
     * @return the color count
     */
    public int numColors()
    {
        return numColors;
    }

    /**
     * Returns the value at the given coordinates.
     *
     * @param x the column index
     * @param y the row index
     * @return the cell value, or {@link #EMPTY} if the cell is empty
     */
    public int get(int x, int y)
    {
        return cells[index(x, y)];
    }

    /**
     * Sets the value at the given coordinates.
     *
     * @param x     the column index
     * @param y     the row index
     * @param value the new cell value
     */
    public void set(int x, int y, int value)
    {
        cells[index(x, y)] = value;
    }

    /**
     * Returns a defensive copy of the internal cell array.
     *
     * @return a copy of all cell values in row-major order
     */
    public int[] cellsCopy()
    {
        return Arrays.copyOf(cells, cells.length);
    }

    /**
     * Returns whether every cell on the board is empty.
     *
     * @return {@code true} if no blocks remain
     */
    public boolean isEmpty()
    {
        for (int cell : cells)
        {
            if (cell != EMPTY)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Counts the number of non-empty cells on the board.
     *
     * @return the remaining block count
     */
    public int remainingBlockCount()
    {
        int count = 0;
        for (int cell : cells)
        {
            if (cell != EMPTY)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns how many blocks of each color remain on the board.
     *
     * @return an array indexed by color where each element is the count for that color
     */
    public int[] colorCounts()
    {
        int[] counts = new int[numColors];
        for (int cell : cells)
        {
            if (cell != EMPTY)
            {
                counts[cell]++;
            }
        }
        return counts;
    }

    /**
     * Returns a deep copy of this board.
     *
     * @return a new board with identical cell contents
     */
    public Board copy()
    {
        return new Board(width, height, numColors, cells);
    }

    /**
     * Finds every removable group (connected component of size two or greater).
     *
     * @return the list of valid groups on the board
     */
    public List<Group> findAllGroups()
    {
        boolean[] visited = new boolean[cells.length];
        List<Group> groups = new ArrayList<>();
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int idx = index(x, y);
                if (visited[idx] || cells[idx] == EMPTY)
                {
                    continue;
                }
                Group group = floodFill(x, y, cells[idx], visited);
                if (group.size() >= 2)
                {
                    groups.add(group);
                }
            }
        }
        return groups;
    }

    /**
     * Finds the connected group containing the cell at the given coordinates.
     *
     * @param x the column index
     * @param y the row index
     * @return the group at that position, or {@code null} if out of bounds, empty,
     *         or the group has fewer than two blocks
     */
    public Group findGroupAt(int x, int y)
    {
        if (!inBounds(x, y) || get(x, y) == EMPTY)
        {
            return null;
        }
        boolean[] visited = new boolean[cells.length];
        Group group = floodFill(x, y, get(x, y), visited);
        return group.size() >= 2 ? group : null;
    }

    /**
     * Returns whether at least one valid move exists on the board.
     *
     * @return {@code true} if any group of size two or greater is present
     */
    public boolean hasAnyMove()
    {
        return !findAllGroups().isEmpty();
    }

    /**
     * Removes a group from the board, then applies gravity and column trimming.
     *
     * @param group the group to remove; all its cells are cleared
     */
    public void removeGroup(Group group)
    {
        for (Point p : group.points())
        {
            set(p.x(), p.y(), EMPTY);
        }
        applyGravity();
        trimEmptyColumns();
    }

    /**
     * Pulls all non-empty cells to the bottom of each column.
     */
    public void applyGravity()
    {
        for (int x = 0; x < width; x++)
        {
            int writeY = height - 1;
            // Scan from bottom to top, compacting blocks downward.
            for (int y = height - 1; y >= 0; y--)
            {
                int value = get(x, y);
                if (value != EMPTY)
                {
                    if (y != writeY)
                    {
                        set(x, writeY, value);
                        set(x, y, EMPTY);
                    }
                    writeY--;
                }
            }
        }
    }

    /**
     * Removes fully empty columns and shifts remaining columns left.
     */
    public void trimEmptyColumns()
    {
        int writeX = 0;
        for (int x = 0; x < width; x++)
        {
            if (!isColumnEmpty(x))
            {
                if (x != writeX)
                {
                    for (int y = 0; y < height; y++)
                    {
                        set(writeX, y, get(x, y));
                        set(x, y, EMPTY);
                    }
                }
                writeX++;
            }
        }
        // Clear any columns that were shifted past the new right edge.
        for (int x = writeX; x < width; x++)
        {
            for (int y = 0; y < height; y++)
            {
                set(x, y, EMPTY);
            }
        }
    }

    /**
     * Returns whether every cell in the given column is empty.
     *
     * @param x the column index
     * @return {@code true} if the column contains no blocks
     */
    private boolean isColumnEmpty(int x)
    {
        for (int y = 0; y < height; y++)
        {
            if (get(x, y) != EMPTY)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Performs a flood fill from the starting cell and returns the connected group.
     *
     * @param startX  the starting column
     * @param startY  the starting row
     * @param color   the color to match
     * @param visited global visited array shared across group discovery
     * @return the connected group of matching color
     */
    private Group floodFill(int startX, int startY, int color, boolean[] visited)
    {
        List<Point> points = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        floodFillRecursive(startX, startY, color, visited, points, seen);
        return new Group(color, points);
    }

    /**
     * Recursively explores orthogonally adjacent cells of the same color.
     *
     * @param x       the current column
     * @param y       the current row
     * @param color   the color being matched
     * @param visited global visited array for the current scan
     * @param points  accumulator for group member coordinates
     * @param seen    set guarding against duplicate point insertion
     */
    private void floodFillRecursive(int x, int y, int color, boolean[] visited, List<Point> points, Set<Long> seen)
    {
        if (!inBounds(x, y))
        {
            return;
        }
        int idx = index(x, y);
        if (visited[idx] || cells[idx] != color)
        {
            return;
        }
        visited[idx] = true;
        long key = pack(x, y);
        if (!seen.add(key))
        {
            return;
        }
        points.add(new Point(x, y));
        floodFillRecursive(x + 1, y, color, visited, points, seen);
        floodFillRecursive(x - 1, y, color, visited, points, seen);
        floodFillRecursive(x, y + 1, color, visited, points, seen);
        floodFillRecursive(x, y - 1, color, visited, points, seen);
    }

    /**
     * Returns whether the coordinates lie within the board.
     *
     * @param x the column index
     * @param y the row index
     * @return {@code true} if in bounds
     */
    private boolean inBounds(int x, int y)
    {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    /**
     * Converts board coordinates to a flat array index.
     *
     * @param x the column index
     * @param y the row index
     * @return the index into the internal cell array
     */
    private int index(int x, int y)
    {
        return y * width + x;
    }

    /**
     * Packs coordinates into a single long for use in a deduplication set.
     *
     * @param x the column index
     * @param y the row index
     * @return a unique key for the coordinate pair
     */
    private static long pack(int x, int y)
    {
        return ((long) x << 32) | (y & 0xffffffffL);
    }

    /**
     * Returns a compact hash representing the full board state.
     * <p>
     * Used for memoization during optional solvability checks. Collisions are
     * possible but acceptable for bounded verification on small boards.
     * </p>
     *
     * @return hash code for the current cell arrangement
     */
    public long stateHash()
    {
        return Arrays.hashCode(cells);
    }

    /**
     * Returns a compact string key representing the full board state.
     * <p>
     * Used for memoization during solvability checks. Each cell is encoded as a
     * single character with an offset so that {@link #EMPTY} maps to character zero.
     *
     * @return a unique string key for the current cell arrangement
     */
    public String stateKey()
    {
        StringBuilder sb = new StringBuilder(width * height * 2);
        for (int cell : cells)
        {
            sb.append((char) (cell + 1));
        }
        return sb.toString();
    }

    /**
     * A coordinate on the board.
     *
     * @param x the column index
     * @param y the row index
     */
    public record Point(int x, int y)
    {
    }

    /**
     * A connected group of same-colored blocks.
     *
     * @param color  the tile color index
     * @param points the member coordinates of the group
     */
    public record Group(int color, List<Point> points)
    {

        /**
         * Returns the number of blocks in this group.
         *
         * @return the group size
         */
        public int size()
        {
            return points.size();
        }
    }
}
