package com.failprooftech.persistence;

import com.failprooftech.model.HighScoreEntry;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Persists the top high-score entries using the Java Preferences API and Base64-encoded
 * Java serialization.
 * <p>
 * Entries are stored under the user preferences node {@code com.failprooftech.highscores}.
 * At most {@link #MAX_ENTRIES} scores are retained, ordered by score descending.
 * </p>
 */
public final class HighScoreStorage
{

    private static final String NODE = "com.failprooftech.highscores";
    private static final String KEY = "entries";
    private static final int MAX_ENTRIES = 10;

    /**
     * Prevents instantiation of this utility class.
     */
    private HighScoreStorage()
    {
    }

    /**
     * Loads high-score entries from user preferences.
     * <p>
     * If no data is stored or deserialization fails, an empty list is returned.
     * </p>
     *
     * @return a mutable list of {@link HighScoreEntry} instances sorted by score descending
     */
    public static List<HighScoreEntry> load()
    {
        Preferences prefs = Preferences.userRoot().node(NODE);
        String encoded = prefs.get(KEY, "");
        if (encoded.isEmpty())
        {
            return new ArrayList<>();
        }
        try
        {
            // Decode and deserialize stored entries.
            byte[] data = Base64.getDecoder().decode(encoded);
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data)))
            {
                Object obj = in.readObject();
                if (obj instanceof List<?> list)
                {
                    List<HighScoreEntry> entries = new ArrayList<>();
                    for (Object item : list)
                    {
                        if (item instanceof HighScoreEntry entry)
                        {
                            entries.add(entry);
                        }
                    }
                    // Keep only valid entries, highest score first.
                    entries.sort(Collections.reverseOrder());
                    return entries;
                }
            }
        }
        catch (IOException | ClassNotFoundException ex)
        {
            System.err.println("Failed to load high scores: " + ex.getMessage());
        }
        return new ArrayList<>();
    }

    /**
     * Adds a high-score entry, re-sorts the list, trims to the top {@link #MAX_ENTRIES},
     * and persists the result.
     *
     * @param entry the score entry to add; must not be {@code null}
     */
    public static void add(HighScoreEntry entry)
    {
        List<HighScoreEntry> entries = load();
        entries.add(entry);
        entries.sort(Collections.reverseOrder());
        if (entries.size() > MAX_ENTRIES)
        {
            entries = new ArrayList<>(entries.subList(0, MAX_ENTRIES));
        }
        save(entries);
    }

    /**
     * Determines whether a score would qualify for the top {@link #MAX_ENTRIES} list.
     *
     * @param score the score to evaluate
     * @return {@code true} if fewer than {@link #MAX_ENTRIES} entries exist or the score
     *         exceeds the lowest stored score; {@code false} otherwise
     */
    public static boolean qualifies(int score)
    {
        List<HighScoreEntry> entries = load();
        if (entries.size() < MAX_ENTRIES)
        {
            return true;
        }
        return score > entries.get(entries.size() - 1).score();
    }

    /**
     * Removes all stored high scores.
     */
    public static void clear()
    {
        Preferences.userRoot().node(NODE).remove(KEY);
    }

    /**
     * Serializes and persists the given high-score entries.
     *
     * @param entries the entries to save; must not be {@code null}
     */
    private static void save(List<HighScoreEntry> entries)
    {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(out))
        {
            oos.writeObject(new ArrayList<>(entries));
            oos.flush();
            String encoded = Base64.getEncoder().encodeToString(out.toByteArray());
            Preferences.userRoot().node(NODE).put(KEY, encoded);
        }
        catch (IOException ex)
        {
            System.err.println("Failed to save high scores: " + ex.getMessage());
        }
    }
}
