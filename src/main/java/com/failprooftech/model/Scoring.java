package com.failprooftech.model;

/**
 * Utility class for computing SameGame move scores.
 * <p>
 * Scoring uses the formula {@code n² - 3n + 4} where {@code n} is the number of
 * blocks removed in a single move.
 */
public final class Scoring
{

    /**
     * Prevents instantiation of this utility class.
     */
    private Scoring()
    {
    }

    /**
     * Returns the points awarded for removing a connected group of blocks.
     * <p>
     * Formula: {@code Points(n) = n² - 3n + 4}. Groups smaller than two blocks
     * score zero.
     *
     * @param groupSize the number of blocks in the removed group
     * @return the points awarded for the group, or {@code 0} if {@code groupSize < 2}
     */
    public static int pointsForGroup(int groupSize)
    {
        if (groupSize < 2)
        {
            return 0;
        }
        return groupSize * groupSize - 3 * groupSize + 4;
    }
}
