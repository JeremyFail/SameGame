package com.failprooftech.model;

import java.util.List;

/**
 * Fast heuristic checks that estimate board layout quality for each generation difficulty.
 */
public final class LikelySolvabilityChecker
{

    /** Prevents instantiation of this utility class. */
    private LikelySolvabilityChecker()
    {
    }

    /**
     * Returns whether a board matches the layout profile for the given difficulty.
     *
     * @param board      the board to evaluate
     * @param difficulty generation difficulty
     * @return {@code true} if the board fits the difficulty profile
     */
    public static boolean matchesDifficulty(Board board, GameSettings.GenerationDifficulty difficulty)
    {
        return profileFor(difficulty).matches(board);
    }

    /**
     * Returns the layout profile for the given generation difficulty.
     *
     * @param difficulty generation difficulty
     * @return the matching profile thresholds
     */
    private static DifficultyProfile profileFor(GameSettings.GenerationDifficulty difficulty)
    {
        return switch (difficulty)
        {
            case EASY -> DifficultyProfile.EASY;
            case MEDIUM -> DifficultyProfile.MEDIUM;
            case HARD -> DifficultyProfile.HARD;
        };
    }

    /**
     * Tunable layout thresholds for a generation difficulty.
     */
    private enum DifficultyProfile
    {
        /** Many removable groups - easy to find moves, but not column-stacked solvable layouts. */
        EASY(0.36, 0.78, 5, 2, 8),
        /** Balanced random layouts with a fair spread of removable groups. */
        MEDIUM(0.24, 1.0, 4, 2, Integer.MAX_VALUE),
        /** Fragmented layouts: mostly pairs, few medium groups, many isolated tiles. */
        HARD(0.08, 0.40, 2, 2, 4);

        private final double minGroupedRatio;
        private final double maxGroupedRatio;
        private final int minGroupCount;
        private final int minLargestGroup;
        private final int maxLargestGroup;

        /**
         * Creates a profile with the given layout thresholds.
         *
         * @param minGroupedRatio minimum fraction of blocks belonging to a removable group
         * @param maxGroupedRatio maximum fraction of blocks belonging to a removable group
         * @param minGroupCount   minimum number of removable groups required
         * @param minLargestGroup minimum size of the largest group
         * @param maxLargestGroup maximum size of the largest group
         */
        DifficultyProfile(double minGroupedRatio, double maxGroupedRatio, int minGroupCount,
                          int minLargestGroup, int maxLargestGroup)
        {
            this.minGroupedRatio = minGroupedRatio;
            this.maxGroupedRatio = maxGroupedRatio;
            this.minGroupCount = minGroupCount;
            this.minLargestGroup = minLargestGroup;
            this.maxLargestGroup = maxLargestGroup;
        }

        /**
         * Returns whether the board satisfies this profile's layout thresholds.
         *
         * @param board the board to evaluate
         * @return {@code true} if all thresholds are met
         */
        boolean matches(Board board)
        {
            if (board.isEmpty() || !board.hasAnyMove())
            {
                return false;
            }

            List<Board.Group> groups = board.findAllGroups();
            if (groups.size() < minGroupCount)
            {
                return false;
            }

            // Measure group count, largest group size, and grouped-cell ratio.
            int groupedCells = 0;
            int largest = 0;
            for (Board.Group group : groups)
            {
                groupedCells += group.size();
                largest = Math.max(largest, group.size());
            }

            if (largest < minLargestGroup || largest > maxLargestGroup)
            {
                return false;
            }

            double ratio = (double) groupedCells / board.remainingBlockCount();
            return ratio >= minGroupedRatio && ratio <= maxGroupedRatio;
        }
    }
}
