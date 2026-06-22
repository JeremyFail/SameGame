package com.failprooftech.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.JFrame;

/**
 * Utilities for scaling logical pixel sizes based on the host display DPI.
 */
public final class UiScale
{

    private UiScale()
    {
    }

    /**
     * Returns the horizontal scale factor for the given component's graphics configuration.
     *
     * @param component reference component, or {@code null} for default scale
     * @return scale factor (1.0 = 96 DPI)
     */
    public static double scaleFactor(Component component)
    {
        if (component == null)
        {
            return 1.0;
        }
        GraphicsConfiguration gc = component.getGraphicsConfiguration();
        if (gc == null)
        {
            return 1.0;
        }
        return gc.getDefaultTransform().getScaleX();
    }

    /**
     * Scales a logical pixel measurement to physical pixels for the given component.
     *
     * @param component reference component
     * @param logical   logical pixel size at 96 DPI
     * @return scaled pixel size
     */
    public static int scale(Component component, int logical)
    {
        return (int) Math.ceil(logical * scaleFactor(component));
    }

    /**
     * Creates a minimum dimension scaled for the reference component's DPI.
     *
     * @param component reference component
     * @param width     logical width
     * @param height    logical height
     * @return scaled minimum dimension
     */
    public static Dimension minimumSize(Component component, int width, int height)
    {
        return new Dimension(scale(component, width), scale(component, height));
    }

    /**
     * Applies a DPI-aware minimum size and prevents the frame from being resized smaller.
     *
     * @param frame        frame to constrain
     * @param owner        owner used for scale reference (usually the main window)
     * @param logicalWidth logical minimum width
     * @param logicalHeight logical minimum height
     */
    public static void applyMinimumSize(JFrame frame, Component owner, int logicalWidth, int logicalHeight)
    {
        Dimension min = minimumSize(owner, logicalWidth, logicalHeight);
        frame.setMinimumSize(min);
        frame.addComponentListener(new ComponentAdapter()
        {
            @Override
            public void componentResized(ComponentEvent e)
            {
                if (frame.getWidth() < min.width || frame.getHeight() < min.height)
                {
                    frame.setSize(
                            Math.max(frame.getWidth(), min.width),
                            Math.max(frame.getHeight(), min.height));
                }
            }
        });
    }
}
