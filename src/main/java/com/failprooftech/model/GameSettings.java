package com.failprooftech.model;

import java.awt.Color;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Objects;

/**
 * Configurable game options including board size, colors, appearance, and sound.
 * <p>
 * Instances are {@link Serializable} and {@link Cloneable}. Dimension and color
 * counts are clamped to documented min/max constants.
 */
public final class GameSettings implements Serializable, Cloneable
{

    /** Minimum width or height for custom board dimensions. */
    public static final int MIN_CUSTOM_DIMENSION = 5;

    /** Maximum width or height for custom board dimensions. */
    public static final int MAX_CUSTOM_DIMENSION = 50;

    /** Minimum number of tile colors. */
    public static final int MIN_COLORS = 3;

    /** Maximum number of tile colors. */
    public static final int MAX_COLORS = 6;

    /** Default countdown timer duration in seconds. */
    public static final int DEFAULT_TIMER_SECONDS = 180;

    /** Minimum sound volume (0%). */
    public static final int MIN_SOUND_VOLUME = 0;

    /** Maximum sound volume (100%). */
    public static final int MAX_SOUND_VOLUME = 100;

    /** Default sound effects volume (75%). */
    public static final int DEFAULT_SOUND_EFFECTS_VOLUME = 75;

    /** Default background music volume (60%). */
    public static final int DEFAULT_BACKGROUND_MUSIC_VOLUME = 50;

    /**
     * Predefined board dimension presets.
     */
    public enum BoardSizePreset
    {

        /** 10×10 board. */
        SMALL(10, 10),

        /** 20×10 board. */
        NORMAL(20, 10),

        /** 20×20 board. */
        LARGE(20, 20),

        /** User-defined dimensions via {@link #customWidth()} and {@link #customHeight()}. */
        CUSTOM(-1, -1);

        private final int width;
        private final int height;

        /**
         * Creates a preset with fixed dimensions.
         *
         * @param width  the preset width, or {@code -1} for custom
         * @param height the preset height, or {@code -1} for custom
         */
        BoardSizePreset(int width, int height)
        {
            this.width = width;
            this.height = height;
        }

        /**
         * Returns the preset width.
         *
         * @return the width in columns
         */
        public int width()
        {
            return width;
        }

        /**
         * Returns the preset height.
         *
         * @return the height in rows
         */
        public int height()
        {
            return height;
        }
    }

    /**
     * Visual style for board tiles.
     */
    public enum Skin
    {

        /** Glossy rounded tiles with modern letter styling. */
        MODERN,

        /** Letter-labeled flat tiles (classic look). */
        CLASSIC,

        /** Marble-style rounded tiles. */
        MARBLES,

        /** Minecraft-inspired block textures. */
        BLOCKCRAFT,

        /** Plastic brick-style blocks. */
        BRICKS,

        /** Distinct geometric shapes per color. */
        SHAPES,

        /** Faceted 3D gemstones with spin animation when selected. */
        GEMS
    }

    /**
     * User interface color theme.
     */
    public enum UiTheme
    {

        /** Light flat theme. */
        FLAT_LIGHT,

        /** Dark flat theme. */
        FLAT_DARK
    }

    /**
     * Board background style.
     */
    public enum Background
    {

        /** Black background. */
        BLACK,

        /** Green felt background. */
        GREEN
    }

    /**
     * Board generation difficulty controlling randomness and layout algorithms.
     */
    public enum GenerationDifficulty
    {

        /** Neighbor-matching fill - soft clusters, lighter shuffle. */
        EASY,

        /** Uniform random fill with moderate shuffle. */
        MEDIUM,

        /** Neighbor-avoiding fill - scattered tiles, heavier shuffle. */
        HARD
    }

    private BoardSizePreset boardSizePreset = BoardSizePreset.NORMAL;
    private int customWidth = 20;
    private int customHeight = 10;
    private int numColors = 5;
    private Color[] tileColors = defaultColors();
    private Skin skin = Skin.MODERN;
    private UiTheme uiTheme = UiTheme.FLAT_LIGHT;
    private Background background = Background.GREEN;
    private boolean timerEnabled = false;
    private int timerSeconds = DEFAULT_TIMER_SECONDS;
    private boolean soundEnabled = true;
    private int soundEffectsVolume = DEFAULT_SOUND_EFFECTS_VOLUME;
    private boolean backgroundMusicEnabled;
    private int backgroundMusicVolume = DEFAULT_BACKGROUND_MUSIC_VOLUME;
    private String languageCode = "en";
    private GenerationDifficulty generationDifficulty = GenerationDifficulty.MEDIUM;
    private int randomness = 50;
    private boolean animationsEnabled = true;
    private boolean enable3DAcceleration = false;

    /**
     * Parses a persisted skin name, including legacy values.
     *
     * @param name the stored skin identifier
     * @return the matching skin
     */
    public static Skin parseSkin(String name)
    {
        if ("LETTER_TILES".equals(name))
        {
            return Skin.CLASSIC;
        }
        return Skin.valueOf(name);
    }

    /**
     * Parses a persisted generation difficulty name, including legacy values.
     *
     * @param name the stored difficulty identifier
     * @return the matching difficulty
     */
    public static GenerationDifficulty parseGenerationDifficulty(String name)
    {
        if ("NORMAL".equals(name))
        {
            return GenerationDifficulty.MEDIUM;
        }
        return GenerationDifficulty.valueOf(name);
    }

    /**
     * Resets all tile colors to the default palette.
     */
    public void resetColorsToDefault()
    {
        tileColors = defaultColors();
    }

    /**
     * Returns the default palette of six tile colors.
     *
     * @return a new array of default {@link Color} values
     */
    public static Color[] defaultColors()
    {
        return new Color[]
        {
                new Color(0, 0, 255),       // Blue  - A
                new Color(255, 0, 0),       // Red   - B
                new Color(255, 0, 255),     // Magenta - C
                new Color(255, 255, 0),     // Yellow - D
                new Color(0, 255, 255),     // Cyan  - E
                new Color(255, 128, 0)      // Orange - F
        };
    }

    /**
     * Returns the display letter associated with a color index.
     *
     * @param index the zero-based color index
     * @return the letter {@code 'A'} through {@code 'F'} for indices 0–5
     */
    public static char letterForColorIndex(int index)
    {
        return (char) ('A' + index);
    }

    /**
     * Returns the effective board width for the current preset or custom size.
     *
     * @return the board width in columns
     */
    public int boardWidth()
    {
        if (boardSizePreset == BoardSizePreset.CUSTOM)
        {
            return customWidth;
        }
        return boardSizePreset.width();
    }

    /**
     * Returns the effective board height for the current preset or custom size.
     *
     * @return the board height in rows
     */
    public int boardHeight()
    {
        if (boardSizePreset == BoardSizePreset.CUSTOM)
        {
            return customHeight;
        }
        return boardSizePreset.height();
    }

    /**
     * Returns the current board size preset.
     *
     * @return the preset
     */
    public BoardSizePreset boardSizePreset()
    {
        return boardSizePreset;
    }

    /**
     * Sets the board size preset and syncs custom dimensions for non-custom presets.
     *
     * @param boardSizePreset the new preset
     */
    public void setBoardSizePreset(BoardSizePreset boardSizePreset)
    {
        this.boardSizePreset = Objects.requireNonNull(boardSizePreset);
        if (boardSizePreset != BoardSizePreset.CUSTOM)
        {
            customWidth = boardSizePreset.width();
            customHeight = boardSizePreset.height();
        }
    }

    /**
     * Returns the custom board width.
     *
     * @return the custom width in columns
     */
    public int customWidth()
    {
        return customWidth;
    }

    /**
     * Sets the custom board width, clamped to
     * [{@link #MIN_CUSTOM_DIMENSION}, {@link #MAX_CUSTOM_DIMENSION}].
     *
     * @param customWidth the desired width
     */
    public void setCustomWidth(int customWidth)
    {
        this.customWidth = clamp(customWidth, MIN_CUSTOM_DIMENSION, MAX_CUSTOM_DIMENSION);
    }

    /**
     * Returns the custom board height.
     *
     * @return the custom height in rows
     */
    public int customHeight()
    {
        return customHeight;
    }

    /**
     * Sets the custom board height, clamped to
     * [{@link #MIN_CUSTOM_DIMENSION}, {@link #MAX_CUSTOM_DIMENSION}].
     *
     * @param customHeight the desired height
     */
    public void setCustomHeight(int customHeight)
    {
        this.customHeight = clamp(customHeight, MIN_CUSTOM_DIMENSION, MAX_CUSTOM_DIMENSION);
    }

    /**
     * Returns the number of tile colors in play.
     *
     * @return the color count
     */
    public int numColors()
    {
        return numColors;
    }

    /**
     * Sets the number of tile colors, clamped to
     * [{@link #MIN_COLORS}, {@link #MAX_COLORS}].
     *
     * @param numColors the desired color count
     */
    public void setNumColors(int numColors)
    {
        this.numColors = clamp(numColors, MIN_COLORS, MAX_COLORS);
    }

    /**
     * Returns a defensive copy of the tile color palette.
     *
     * @return a copy of all tile colors
     */
    public Color[] tileColors()
    {
        return Arrays.copyOf(tileColors, tileColors.length);
    }

    /**
     * Returns the tile color at the given index.
     *
     * @param index the color index
     * @return the color at that index
     */
    public Color colorAt(int index)
    {
        return tileColors[index];
    }

    /**
     * Sets the tile color at the given index.
     *
     * @param index the color index
     * @param color the new color
     */
    public void setColorAt(int index, Color color)
    {
        tileColors[index] = color;
    }

    /**
     * Returns the current tile skin.
     *
     * @return the skin
     */
    public Skin skin()
    {
        return skin;
    }

    /**
     * Sets the tile skin.
     *
     * @param skin the new skin
     */
    public void setSkin(Skin skin)
    {
        this.skin = Objects.requireNonNull(skin);
    }

    /**
     * Returns the current UI theme.
     *
     * @return the theme
     */
    public UiTheme uiTheme()
    {
        return uiTheme;
    }

    /**
     * Sets the UI theme.
     *
     * @param uiTheme the new theme
     */
    public void setUiTheme(UiTheme uiTheme)
    {
        this.uiTheme = Objects.requireNonNull(uiTheme);
    }

    /**
     * Returns the board background style.
     *
     * @return the background style
     */
    public Background background()
    {
        return background;
    }

    /**
     * Sets the board background style.
     *
     * @param background the new background style
     */
    public void setBackground(Background background)
    {
        this.background = Objects.requireNonNull(background);
    }

    /**
     * Returns whether the countdown timer is enabled.
     *
     * @return {@code true} if the timer is active
     */
    public boolean timerEnabled()
    {
        return timerEnabled;
    }

    /**
     * Enables or disables the countdown timer.
     *
     * @param timerEnabled {@code true} to enable the timer
     */
    public void setTimerEnabled(boolean timerEnabled)
    {
        this.timerEnabled = timerEnabled;
    }

    /**
     * Returns the timer duration in seconds.
     *
     * @return the timer length
     */
    public int timerSeconds()
    {
        return timerSeconds;
    }

    /**
     * Sets the timer duration in seconds (minimum one second).
     *
     * @param timerSeconds the desired duration
     */
    public void setTimerSeconds(int timerSeconds)
    {
        this.timerSeconds = Math.max(1, timerSeconds);
    }

    /**
     * Returns whether sound effects are enabled.
     *
     * @return {@code true} if sound is on
     */
    public boolean soundEnabled()
    {
        return soundEnabled;
    }

    /**
     * Enables or disables sound effects.
     *
     * @param soundEnabled {@code true} to enable sound
     */
    public void setSoundEnabled(boolean soundEnabled)
    {
        this.soundEnabled = soundEnabled;
    }

    /**
     * Returns the sound effects volume (0–100).
     *
     * @return volume percentage
     */
    public int soundEffectsVolume()
    {
        return soundEffectsVolume;
    }

    /**
     * Sets the sound effects volume (0–100).
     *
     * @param soundEffectsVolume volume percentage
     */
    public void setSoundEffectsVolume(int soundEffectsVolume)
    {
        this.soundEffectsVolume = clamp(soundEffectsVolume, MIN_SOUND_VOLUME, MAX_SOUND_VOLUME);
    }

    /**
     * Returns whether background music is enabled.
     *
     * @return {@code true} if background music is on
     */
    public boolean backgroundMusicEnabled()
    {
        return backgroundMusicEnabled;
    }

    /**
     * Enables or disables background music.
     *
     * @param backgroundMusicEnabled {@code true} to enable background music
     */
    public void setBackgroundMusicEnabled(boolean backgroundMusicEnabled)
    {
        this.backgroundMusicEnabled = backgroundMusicEnabled;
    }

    /**
     * Returns the background music volume (0–100).
     *
     * @return volume percentage
     */
    public int backgroundMusicVolume()
    {
        return backgroundMusicVolume;
    }

    /**
     * Sets the background music volume (0–100).
     *
     * @param backgroundMusicVolume volume percentage
     */
    public void setBackgroundMusicVolume(int backgroundMusicVolume)
    {
        this.backgroundMusicVolume = clamp(backgroundMusicVolume, MIN_SOUND_VOLUME, MAX_SOUND_VOLUME);
    }

    /**
     * Returns the active UI language code.
     *
     * @return language code such as {@code en}
     */
    public String languageCode()
    {
        return languageCode;
    }

    /**
     * Sets the UI language code.
     *
     * @param languageCode language code such as {@code en}
     */
    public void setLanguageCode(String languageCode)
    {
        this.languageCode = languageCode == null || languageCode.isBlank() ? "en" : languageCode;
    }

    /**
     * Returns the board generation difficulty.
     *
     * @return generation difficulty
     */
    public GenerationDifficulty generationDifficulty()
    {
        return generationDifficulty;
    }

    /**
     * Sets the board generation difficulty.
     *
     * @param generationDifficulty the new difficulty
     */
    public void setGenerationDifficulty(GenerationDifficulty generationDifficulty)
    {
        this.generationDifficulty = Objects.requireNonNull(generationDifficulty);
    }

    /**
     * Returns the randomness factor for board generation (0–100).
     *
     * @return randomness percentage
     */
    public int randomness()
    {
        return randomness;
    }

    /**
     * Sets the randomness factor for board generation, clamped to 0–100.
     *
     * @param randomness desired randomness
     */
    public void setRandomness(int randomness)
    {
        this.randomness = clamp(randomness, 0, 100);
    }

    /**
     * Returns whether move animations are enabled.
     *
     * @return {@code true} if animations play
     */
    public boolean animationsEnabled()
    {
        return animationsEnabled;
    }

    /**
     * Enables or disables move animations.
     *
     * @param animationsEnabled {@code true} to animate moves
     */
    public void setAnimationsEnabled(boolean animationsEnabled)
    {
        this.animationsEnabled = animationsEnabled;
    }

    /**
     * Returns whether the active skin supports an idle selection animation.
     *
     * @return {@code true} for skins with a selection-time animation (e.g. gem spin)
     */
    public boolean skinHasSelectionAnimation()
    {
        return switch (skin)
        {
            case GEMS -> true;
            default -> false;
        };
    }

    /**
     * Returns whether selection animations should play for the active skin.
     * Requires both move animations and a skin that supports selection animation.
     *
     * @return {@code true} when selection animation is active
     */
    public boolean selectionAnimationEnabled()
    {
        return animationsEnabled && skinHasSelectionAnimation();
    }

    /**
     * Returns whether OpenGL 3D rendering is enabled for supported skins.
     *
     * @return {@code true} if 3D acceleration should be used when available
     */
    public boolean enable3DAcceleration()
    {
        return enable3DAcceleration;
    }

    /**
     * Enables or disables OpenGL 3D rendering for supported skins.
     *
     * @param enable3DAcceleration {@code true} to prefer 3D when available
     */
    public void setEnable3DAcceleration(boolean enable3DAcceleration)
    {
        this.enable3DAcceleration = enable3DAcceleration;
    }

    /**
     * Returns the {@link Color} used to paint the board background area.
     *
     * @return black or green depending on {@link #background()}
     */
    public Color backgroundColor()
    {
        return background == Background.GREEN ? new Color(0, 96, 0) : Color.BLACK;
    }

    /**
     * Clamps an integer value to the inclusive range [{@code min}, {@code max}].
     *
     * @param value the value to clamp
     * @param min   the minimum allowed value
     * @param max   the maximum allowed value
     * @return the clamped value
     */
    private static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Returns a deep copy of this settings object.
     *
     * @return a cloned settings instance with copied tile colors
     * @throws AssertionError if cloning is not supported
     */
    @Override
    public GameSettings clone()
    {
        try
        {
            GameSettings copy = (GameSettings) super.clone();
            copy.tileColors = tileColors.clone();
            return copy;
        }
        catch (CloneNotSupportedException ex)
        {
            throw new AssertionError(ex);
        }
    }
}
