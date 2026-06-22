package com.failprooftech.model;

/**
 * Determines whether a SameGame board can be cleared completely.
 * <p>
 * Uses depth-first search with compact memoization. Intended for optional verification
 * or small boards - not used on the hot path during board generation.
 * Search is bounded by {@link #MAX_NODES} visited states and {@link #MAX_MEMO_SIZE}
 * cached entries to cap memory use.
 * </p>
 */
public final class SolvabilityChecker
{

    /** Maximum number of board states to explore before giving up. */
    private static final int MAX_NODES = 25_000;

    /** Maximum memo entries before treating the state as unsolvable. */
    private static final int MAX_MEMO_SIZE = 25_000;

    /**
     * Prevents instantiation of this utility class.
     */
    private SolvabilityChecker()
    {
    }

    /**
     * Returns whether the given board can be solved (cleared entirely).
     *
     * @param board the board to test
     * @return {@code true} if a sequence of valid moves clears the board
     */
    public static boolean isSolvable(Board board)
    {
        long[] memoKeys = new long[MAX_MEMO_SIZE];
        boolean[] memoValues = new boolean[MAX_MEMO_SIZE];
        return isSolvable(board, memoKeys, memoValues, new int[]{0}, new int[]{0});
    }

    /**
     * Recursive DFS helper with compact memoization and strict resource limits.
     *
     * @param board        the current board state
     * @param memoKeys     flat array of cached state keys
     * @param memoValues   parallel array of cached results
     * @param memoSize     current number of memo entries (single-element array for mutability)
     * @param nodesVisited number of states explored so far (single-element array)
     * @return {@code true} if the board is solvable from this state
     */
    private static boolean isSolvable(Board board, long[] memoKeys, boolean[] memoValues,
                                      int[] memoSize, int[] nodesVisited)
    {
        if (board.isEmpty())
        {
            return true;
        }

        nodesVisited[0]++;
        if (nodesVisited[0] > MAX_NODES || memoSize[0] >= MAX_MEMO_SIZE)
        {
            return false;
        }

        long key = board.stateHash();
        int cachedIndex = findMemo(memoKeys, memoValues, memoSize[0], key);
        if (cachedIndex >= 0)
        {
            return memoValues[cachedIndex];
        }

        var groups = board.findAllGroups();
        if (groups.isEmpty())
        {
            storeMemo(memoKeys, memoValues, memoSize, key, false);
            return false;
        }

        // Try removing each valid group; succeed if any branch clears the board.
        for (Board.Group group : groups)
        {
            Board next = board.copy();
            next.removeGroup(group);
            if (isSolvable(next, memoKeys, memoValues, memoSize, nodesVisited))
            {
                storeMemo(memoKeys, memoValues, memoSize, key, true);
                return true;
            }
        }

        storeMemo(memoKeys, memoValues, memoSize, key, false);
        return false;
    }

    /**
     * Looks up a memoized result for the given state hash.
     *
     * @param memoKeys   cached keys
     * @param memoValues cached values
     * @param size       number of entries
     * @param key        state hash to find
     * @return index of the entry, or {@code -1} if not cached
     */
    private static int findMemo(long[] memoKeys, boolean[] memoValues, int size, long key)
    {
        for (int i = 0; i < size; i++)
        {
            if (memoKeys[i] == key)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Stores a solvability result in the memo tables if space remains.
     *
     * @param memoKeys   cached keys
     * @param memoValues cached values
     * @param memoSize   current size (incremented on store)
     * @param key        state hash
     * @param value      solvability result
     */
    private static void storeMemo(long[] memoKeys, boolean[] memoValues, int[] memoSize,
                                   long key, boolean value)
    {
        if (memoSize[0] < MAX_MEMO_SIZE)
        {
            memoKeys[memoSize[0]] = key;
            memoValues[memoSize[0]] = value;
            memoSize[0]++;
        }
    }
}
