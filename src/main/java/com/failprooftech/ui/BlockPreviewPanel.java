package com.failprooftech.ui;

import com.failprooftech.model.GameSettings;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/**
 * Clickable preview of a single board block using the active skin and 3D setting.
 */
final class BlockPreviewPanel extends JPanel
{

    private static final int PREVIEW_SIZE = 44;

    private final int colorIndex;
    private Color color;
    private GameSettings.Skin skin;
    private boolean enable3D;

    /**
     * Creates a fixed-size preview for one palette color.
     *
     * @param colorIndex palette index
     * @param color      current display color
     * @param skin       active tile skin
     * @param enable3D   whether 3D gem rendering is requested
     */
    BlockPreviewPanel(int colorIndex, Color color, GameSettings.Skin skin, boolean enable3D)
    {
        this.colorIndex = colorIndex;
        this.color = color;
        this.skin = skin;
        this.enable3D = enable3D;
        setPreferredSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        setMinimumSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        setBackground(Color.BLACK);
    }

    /**
     * Updates preview appearance when color, skin, or 3D setting changes.
     *
     * @param color color
     * @param skin skin
     * @param enable3D enable 3D
     */
    void update(Color color, GameSettings.Skin skin, boolean enable3D)
    {
        this.color = color;
        this.skin = skin;
        this.enable3D = enable3D;
        repaint();
    }

    /**
     * Renders a centered tile preview using the active skin.
     *
     * @param g graphics
     */
    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        GameSettings previewSettings = new GameSettings();
        previewSettings.setSkin(skin);
        previewSettings.setColorAt(colorIndex, color);
        previewSettings.setEnable3DAcceleration(
                enable3D && OpenGLGemCapability.isAvailable());

        int size = Math.min(getWidth(), getHeight()) - 2;
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;
        TileRenderer.drawCell(g2, x, y, size, colorIndex, previewSettings, false);
        g2.dispose();
    }
}
