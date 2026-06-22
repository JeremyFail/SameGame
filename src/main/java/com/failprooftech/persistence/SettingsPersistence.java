package com.failprooftech.persistence;

import com.failprooftech.model.GameSettings;

import java.awt.Color;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Loads and saves {@link GameSettings} using the Java Preferences API.
 * <p>
 * Settings are stored under the user preferences node {@code com.failprooftech}.
 * </p>
 */
public final class SettingsPersistence
{

    private static final String NODE = "com.failprooftech";

    /**
     * Prevents instantiation of this utility class.
     */
    private SettingsPersistence()
    {
    }

    /**
     * Loads game settings from user preferences.
     *
     * @return a {@link GameSettings} instance populated from stored preferences
     */
    public static GameSettings load()
    {
        Preferences prefs = preferences();
        GameSettings settings = new GameSettings();

        // Board dimensions and color count.
        String preset = prefs.get("boardSizePreset", GameSettings.BoardSizePreset.NORMAL.name());
        settings.setBoardSizePreset(GameSettings.BoardSizePreset.valueOf(preset));
        settings.setCustomWidth(prefs.getInt("customWidth", 20));
        settings.setCustomHeight(prefs.getInt("customHeight", 10));
        settings.setNumColors(prefs.getInt("numColors", 5));

        // Tile colors.
        Color[] colors = GameSettings.defaultColors();
        for (int i = 0; i < colors.length; i++)
        {
            colors[i] = new Color(prefs.getInt("color" + i, colors[i].getRGB()));
        }
        for (int i = 0; i < colors.length; i++)
        {
            settings.setColorAt(i, colors[i]);
        }

        // Appearance, timer, sound, and generation options.
        settings.setSkin(GameSettings.parseSkin(prefs.get("skin", GameSettings.Skin.MODERN.name())));
        settings.setUiTheme(GameSettings.UiTheme.valueOf(prefs.get("uiTheme", GameSettings.UiTheme.FLAT_LIGHT.name())));
        settings.setBackground(GameSettings.Background.valueOf(
                prefs.get("background", GameSettings.Background.GREEN.name())));
        settings.setTimerEnabled(prefs.getBoolean("timerEnabled", false));
        settings.setTimerSeconds(prefs.getInt("timerSeconds", GameSettings.DEFAULT_TIMER_SECONDS));
        settings.setSoundEnabled(prefs.getBoolean("soundEnabled", true));
        settings.setSoundEffectsVolume(prefs.getInt("soundEffectsVolume", GameSettings.DEFAULT_SOUND_EFFECTS_VOLUME));
        settings.setBackgroundMusicEnabled(prefs.getBoolean("backgroundMusicEnabled", false));
        settings.setBackgroundMusicVolume(prefs.getInt("backgroundMusicVolume", GameSettings.DEFAULT_BACKGROUND_MUSIC_VOLUME));
        settings.setLanguageCode(prefs.get("languageCode", "en"));
        settings.setGenerationDifficulty(GameSettings.parseGenerationDifficulty(
                prefs.get("generationDifficulty", GameSettings.GenerationDifficulty.MEDIUM.name())));
        settings.setRandomness(prefs.getInt("randomness", 50));
        settings.setAnimationsEnabled(prefs.getBoolean("animationsEnabled", true));
        settings.setEnable3DAcceleration(prefs.getBoolean("enable3DAcceleration", false));

        return settings;
    }

    /**
     * Persists the given game settings to user preferences.
     *
     * @param settings the settings to save; must not be {@code null}
     */
    public static void save(GameSettings settings)
    {
        Preferences prefs = preferences();

        prefs.put("boardSizePreset", settings.boardSizePreset().name());
        prefs.putInt("customWidth", settings.customWidth());
        prefs.putInt("customHeight", settings.customHeight());
        prefs.putInt("numColors", settings.numColors());

        Color[] colors = settings.tileColors();
        for (int i = 0; i < colors.length; i++)
        {
            prefs.putInt("color" + i, colors[i].getRGB());
        }

        prefs.put("skin", settings.skin().name());
        prefs.put("uiTheme", settings.uiTheme().name());
        prefs.put("background", settings.background().name());
        prefs.putBoolean("timerEnabled", settings.timerEnabled());
        prefs.putInt("timerSeconds", settings.timerSeconds());
        prefs.putBoolean("soundEnabled", settings.soundEnabled());
        prefs.putInt("soundEffectsVolume", settings.soundEffectsVolume());
        prefs.putBoolean("backgroundMusicEnabled", settings.backgroundMusicEnabled());
        prefs.putInt("backgroundMusicVolume", settings.backgroundMusicVolume());
        prefs.put("languageCode", settings.languageCode());
        prefs.put("generationDifficulty", settings.generationDifficulty().name());
        prefs.putInt("randomness", settings.randomness());
        prefs.putBoolean("animationsEnabled", settings.animationsEnabled());
        prefs.putBoolean("enable3DAcceleration", settings.enable3DAcceleration());

        flush(prefs);
    }

    /**
     * Loads the last saved main-window bounds, if any and still on-screen.
     *
     * @return saved bounds, or empty if none stored or off-screen
     */
    public static Optional<Rectangle> loadWindowBounds()
    {
        Preferences prefs = preferences();
        int width = prefs.getInt("windowWidth", -1);
        int height = prefs.getInt("windowHeight", -1);
        if (width < 200 || height < 200)
        {
            return Optional.empty();
        }

        int x = prefs.getInt("windowX", -1);
        int y = prefs.getInt("windowY", -1);
        Rectangle bounds = new Rectangle(x, y, width, height);
        if (!isOnScreen(bounds))
        {
            return Optional.empty();
        }
        return Optional.of(bounds);
    }

    /**
     * Persists the main-window bounds.
     *
     * @param x      window x position
     * @param y      window y position
     * @param width  window width in pixels
     * @param height window height in pixels
     */
    public static void saveWindowBounds(int x, int y, int width, int height)
    {
        Preferences prefs = preferences();
        prefs.putInt("windowX", x);
        prefs.putInt("windowY", y);
        prefs.putInt("windowWidth", width);
        prefs.putInt("windowHeight", height);
        flush(prefs);
    }

    /**
     * Removes all persisted application settings (game options and window bounds).
     */
    public static void clearAll()
    {
        Preferences prefs = preferences();
        try
        {
            prefs.clear();
            flush(prefs);
        }
        catch (BackingStoreException ex)
        {
            System.err.println("Same Game: failed to clear settings: " + ex.getMessage());
        }
    }

    /** Returns the user preferences node for application settings. */
    private static Preferences preferences()
    {
        return Preferences.userRoot().node(NODE);
    }

    /** Flushes pending preference changes to persistent storage. */
    private static void flush(Preferences prefs)
    {
        try
        {
            prefs.flush();
            prefs.sync();
        }
        catch (BackingStoreException ex)
        {
            System.err.println("Same Game: failed to persist settings: " + ex.getMessage());
        }
    }

    /** Returns whether any part of {@code bounds} intersects a display device. */
    private static boolean isOnScreen(Rectangle bounds)
    {
        for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
        {
            if (device.getDefaultConfiguration().getBounds().intersects(bounds))
            {
                return true;
            }
        }
        return false;
    }
}
