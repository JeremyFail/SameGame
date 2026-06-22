package com.failprooftech.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Immutable record of a single high-score achievement.
 * <p>
 * Entries are ordered by score in descending order via {@link #compareTo}.
 */
public final class HighScoreEntry implements Serializable, Comparable<HighScoreEntry>
{

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final String name;
    private final String initials;
    private final int score;
    private final int width;
    private final int height;
    private final int numColors;
    private final String date;

    /**
     * Creates a high-score entry with the current date and time.
     *
     * @param name      the player's display name
     * @param initials  the player's initials
     * @param score     the achieved score
     * @param width     the board width when the score was earned
     * @param height    the board height when the score was earned
     * @param numColors the number of colors on the board
     */
    public HighScoreEntry(String name, String initials, int score, int width, int height, int numColors)
    {
        this(name, initials, score, width, height, numColors, LocalDateTime.now().format(FORMATTER));
    }

    /**
     * Creates a high-score entry with an explicit date string.
     *
     * @param name      the player's display name
     * @param initials  the player's initials
     * @param score     the achieved score
     * @param width     the board width when the score was earned
     * @param height    the board height when the score was earned
     * @param numColors the number of colors on the board
     * @param date      the formatted date string for this entry
     */
    public HighScoreEntry(String name, String initials, int score, int width, int height, int numColors, String date)
    {
        this.name = Objects.requireNonNull(name);
        this.initials = Objects.requireNonNull(initials);
        this.score = score;
        this.width = width;
        this.height = height;
        this.numColors = numColors;
        this.date = date;
    }

    /**
     * Returns the player's display name.
     *
     * @return the display name
     */
    public String name()
    {
        return name;
    }

    /**
     * Returns the player's initials.
     *
     * @return the initials
     */
    public String initials()
    {
        return initials;
    }

    /**
     * Returns the achieved score.
     *
     * @return the score value
     */
    public int score()
    {
        return score;
    }

    /**
     * Returns the board width for this entry.
     *
     * @return the board width
     */
    public int width()
    {
        return width;
    }

    /**
     * Returns the board height for this entry.
     *
     * @return the board height
     */
    public int height()
    {
        return height;
    }

    /**
     * Returns the number of colors used on the board.
     *
     * @return the color count
     */
    public int numColors()
    {
        return numColors;
    }

    /**
     * Returns the formatted date string for this entry.
     *
     * @return the date string
     */
    public String date()
    {
        return date;
    }

    /**
     * Returns a human-readable board dimension description.
     *
     * @return a string in the form {@code "width×height"}
     */
    public String boardDescription()
    {
        return width + "×" + height;
    }

    /**
     * Compares this entry to another by score in descending order.
     *
     * @param other the entry to compare against
     * @return a negative integer if this score is higher, zero if equal,
     *         or a positive integer if this score is lower
     */
    @Override
    public int compareTo(HighScoreEntry other)
    {
        return Integer.compare(other.score, score);
    }
}
