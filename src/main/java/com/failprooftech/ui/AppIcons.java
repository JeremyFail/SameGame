package com.failprooftech.ui;

import javax.imageio.ImageIO;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads application icons from {@code /icons/} on the classpath and applies them to windows.
 */
public final class AppIcons
{

    private static final int[] ICON_SIZES = {16, 20, 26, 28, 32, 40, 48, 64, 128, 256};

    private static List<Image> cachedIcons;

    private AppIcons()
    {
    }

    /**
     * Sets the dock/taskbar icon when supported by the platform.
     */
    public static void installTaskbarIcon()
    {
        try
        {
            if (!Taskbar.isTaskbarSupported())
            {
                return;
            }
            Taskbar taskbar = Taskbar.getTaskbar();
            if (!taskbar.isSupported(Taskbar.Feature.ICON_IMAGE))
            {
                return;
            }
            Image icon = preferredIcon(128);
            if (icon != null)
            {
                taskbar.setIconImage(icon);
            }
        }
        catch (Exception ex)
        {
            System.err.println("Same Game: could not set taskbar icon: " + ex.getMessage());
        }
    }

    /**
     * Applies all available icon sizes to a frame or dialog.
     *
     * @param window the window to decorate
     */
    public static void applyTo(Window window)
    {
        List<Image> icons = icons();
        if (!icons.isEmpty())
        {
            window.setIconImages(icons);
        }
    }

    /**
     * Returns the cached icon list, loading from the classpath on first access.
     *
     * @return icon list
     */
    private static List<Image> icons()
    {
        if (cachedIcons == null)
        {
            cachedIcons = loadIcons();
        }
        return cachedIcons;
    }

    /**
     * Returns the icon closest to {@code preferredSize}, or the largest available icon.
     *
     * @param preferredSize preferred size
     * @return icon
     */
    private static Image preferredIcon(int preferredSize)
    {
        for (Image image : icons())
        {
            if (image.getWidth(null) == preferredSize)
            {
                return image;
            }
        }
        return icons().isEmpty() ? null : icons().get(icons().size() - 1);
    }

    /**
     * Loads all configured icon sizes from {@code /icons/}.
     *
     * @return icon list
     */
    private static List<Image> loadIcons()
    {
        List<Image> images = new ArrayList<>();
        for (int size : ICON_SIZES)
        {
            Image image = loadIcon(size);
            if (image != null)
            {
                images.add(image);
            }
        }
        return Collections.unmodifiableList(images);
    }

    /**
     * Loads a single PNG icon from the classpath, or {@code null} if missing.
     *
     * @param size size
     * @return icon
     */
    private static Image loadIcon(int size)
    {
        String path = "/icons/icon" + size + ".png";
        try (InputStream input = AppIcons.class.getResourceAsStream(path))
        {
            if (input == null)
            {
                return null;
            }
            return ImageIO.read(input);
        }
        catch (IOException ex)
        {
            System.err.println("Same Game: failed to load icon " + path + ": " + ex.getMessage());
            return null;
        }
    }
}
