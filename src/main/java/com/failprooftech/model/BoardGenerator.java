package com.failprooftech.model;

import java.util.Random;

/**
 * Generates boards according to the configured generation difficulty.
 */
public final class BoardGenerator
{

    private static final int MAX_GENERATION_ATTEMPTS = 10;

    /** Prevents instantiation of this utility class. */
    private BoardGenerator()
    {
    }

    /**
     * Generates a board using the given settings and seed.
     *
     * @param settings game settings
     * @param seed     random seed
     * @return generated board and seed
     * @throws IllegalStateException if generation fails repeatedly
     */
    public static GeneratedBoard generate(GameSettings settings, long seed)
    {
        Random random = new Random(seed);
        long currentSeed = seed;

        // Retry with new seeds until a playable, non-empty board is produced.
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++)
        {
            Board board = buildForDifficulty(settings, random);
            if (board.hasAnyMove() && !board.isEmpty())
            {
                return new GeneratedBoard(board, currentSeed);
            }
            currentSeed = random.nextLong();
            random.setSeed(currentSeed);
        }

        throw new IllegalStateException(
                "Failed to generate a board after " + MAX_GENERATION_ATTEMPTS + " attempts");
    }

    /**
     * Dispatches to the builder for the active generation difficulty.
     *
     * @param settings game settings
     * @param random   random source
     * @return a newly built board
     */
    private static Board buildForDifficulty(GameSettings settings, Random random)
    {
        return RandomBoardBuilder.build(settings, random);
    }

    /**
     * Generated board and seed pair.
     *
     * @param board the board
     * @param seed  the seed
     */
    public record GeneratedBoard(Board board, long seed)
    {
    }
}
