package com.failprooftech.ui;

import com.failprooftech.model.GameSettings;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Facade that renders gems with OpenGL when available, otherwise 2D facets.
 */
public final class GemRenderer
{

    private GemRenderer()
    {
    }

    /**
     * Draws a gem tile using 3D OpenGL when enabled and supported, else 2D facets.
     *
     * @param g2           target graphics context
     * @param x            tile left edge in pixels
     * @param y            tile top edge in pixels
     * @param size         tile width and height in pixels
     * @param base         gem base color
     * @param colorIndex   palette index (selects gem shape)
     * @param highlighted  whether to draw a selection overlay
     * @param spinDegrees  Y-axis spin angle for the Gems skin
     * @param settings     game settings (3D toggle and colors)
     */
    public static void draw(Graphics2D g2, int x, int y, int size, Color base,
                            int colorIndex, boolean highlighted, float spinDegrees,
                            GameSettings settings)
    {
        if (settings != null && settings.enable3DAcceleration() && OpenGLGemCapability.isAvailable())
        {
            GemRenderer3D.draw(g2, x, y, size, base, colorIndex, highlighted, spinDegrees);
            return;
        }
        GemRenderer2D.draw(g2, x, y, size, base, colorIndex, highlighted, spinDegrees);
    }
}
