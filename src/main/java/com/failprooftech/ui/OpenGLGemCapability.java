package com.failprooftech.ui;

import com.failprooftech.model.GameSettings;

/**
 * Probes OpenGL gem rendering support once at application startup.
 * <p>
 * Set {@link #FEATURE_ENABLED} to {@code true} when re-enabling 3D gem rendering
 * in a future release (restore the Advanced Options checkbox and startup probe).
 * </p>
 */
public final class OpenGLGemCapability
{

    /** Master switch for 3D gem rendering - off until a future release. */
    public static final boolean FEATURE_ENABLED = false;

    private static volatile boolean probed;
    private static volatile boolean available;
    private static volatile String unavailableReason = "";

    private OpenGLGemCapability()
    {
    }

    /**
     * Returns whether 3D gem rendering is enabled in this build.
     *
     * @return {@code true} when {@link #FEATURE_ENABLED} is on
     */
    public static boolean isFeatureEnabled()
    {
        return FEATURE_ENABLED;
    }

    /**
     * Probes OpenGL on a background thread. Call from {@code main} before showing the UI.
     */
    public static void probeAtStartup()
    {
        if (probed)
        {
            return;
        }
        if (!FEATURE_ENABLED)
        {
            available = false;
            probed = true;
            return;
        }
        Boolean result = GemRenderer3D.probeAtStartup();
        available = Boolean.TRUE.equals(result);
        if (!available && unavailableReason.isEmpty())
        {
            unavailableReason = "OpenGL initialization or test render failed.";
        }
        if (available)
        {
            System.out.println("Same Game: OpenGL 3D gem rendering is enabled.");
        }
        else
        {
            System.err.println("Same Game: OpenGL 3D gems unavailable - " + unavailableReason);
            if (Runtime.version().feature() >= 21)
            {
                System.err.println("Same Game: On Java 21+, launch with "
                        + "--enable-native-access=ALL-UNNAMED if native libraries were blocked.");
            }
        }
        probed = true;
    }

    /**
     * Returns whether OpenGL gem rendering passed the startup probe.
     *
     * @return {@code true} when the feature is enabled and the probe succeeded
     */
    public static boolean isAvailable()
    {
        return FEATURE_ENABLED && available;
    }

    /**
     * Returns a user-facing reason when {@link #isAvailable()} is {@code false}.
     *
     * @return localized explanation text
     */
    public static String unavailableReason()
    {
        return unavailableReason.isEmpty()
                ? "OpenGL is not available on this system."
                : unavailableReason;
    }

    /** Records probe failure so {@link #isAvailable()} stays false. */
    static void markUnavailable(String reason)
    {
        available = false;
        unavailableReason = reason;
    }

    /**
     * Applies startup probe results to loaded settings (forces 3D off when unsupported).
     *
     * @param settings settings loaded at startup
     */
    public static void applyToSettings(GameSettings settings)
    {
        if (!FEATURE_ENABLED || !isAvailable() || Boolean.getBoolean("samegame.disable3d"))
        {
            settings.setEnable3DAcceleration(false);
        }
    }
}
