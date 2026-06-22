package com.failprooftech.ui;

import com.failprooftech.model.Board;
import com.failprooftech.model.GameSettings;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders individual board tiles for all game skins.
 */
public final class TileRenderer
{

    private static final Color FRAME_LIGHT = new Color(168, 168, 168);
    private static final Color FRAME_MID = new Color(112, 112, 112);
    private static final Color FRAME_DARK = new Color(80, 80, 80);

    /** Minecraft-style base tones per color index (A–F). */
    private static final Color[] BLOCKCRAFT_BASE = {
            new Color(31, 67, 140),    // A: lapis
            new Color(142, 32, 32),    // B: redstone / nether
            new Color(36, 120, 56),    // C: emerald
            new Color(198, 168, 36),   // D: gold
            new Color(92, 214, 224),   // E: diamond
            new Color(134, 96, 67)     // F: dirt
    };

    private TileRenderer()
    {
    }

    /**
     * Draws a tile at the given pixel position.
     *
     * @param g2          target graphics context
     * @param x           tile left edge in pixels
     * @param y           tile top edge in pixels
     * @param size        tile width and height in pixels
     * @param colorIndex  palette index
     * @param settings    active game settings (skin and colors)
     * @param highlighted whether to draw a selection overlay
     */
    public static void drawCell(Graphics2D g2, int x, int y, int size, int colorIndex,
                                GameSettings settings, boolean highlighted)
    {
        drawCell(g2, x, y, size, colorIndex, settings, highlighted, 0f);
    }

    /**
     * Draws a tile with optional spin rotation (used by the Gems skin).
     *
     * @param g2          target graphics context
     * @param x           tile left edge in pixels
     * @param y           tile top edge in pixels
     * @param size        tile width and height in pixels
     * @param colorIndex  palette index
     * @param settings    active game settings (skin and colors)
     * @param highlighted whether to draw a selection overlay
     * @param spinDegrees Y-axis spin angle for the Gems skin
     */
    public static void drawCell(Graphics2D g2, int x, int y, int size, int colorIndex,
                                GameSettings settings, boolean highlighted, float spinDegrees)
    {
        Color base = settings.colorAt(colorIndex);

        switch (settings.skin())
        {
            case MARBLES -> drawMarbleCell(g2, x, y, size, base, highlighted);
            case CLASSIC -> drawLetterTile(g2, x, y, size, base, colorIndex, highlighted);
            case BLOCKCRAFT -> drawBlockcraft(g2, x, y, size, base, colorIndex, highlighted);
            case BRICKS -> drawBrick(g2, x, y, size, base, highlighted);
            case SHAPES -> drawShapeTile(g2, x, y, size, base, colorIndex, highlighted);
            case MODERN -> drawModernTile(g2, x, y, size, base, colorIndex, highlighted);
            case GEMS -> GemRenderer.draw(g2, x, y, size, base, colorIndex, highlighted, spinDegrees, settings);
        }
    }

    /**
     * Draws a marble tile.
     * 
     * @param g2 target graphics context
     * @param x marble left edge in pixels
     * @param y marble top edge in pixels
     * @param size marble diameter in pixels
     * @param base base color
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawMarbleCell(Graphics2D g2, int x, int y, int size, Color base, boolean highlighted)
    {
        int inset = Math.max(1, size / 12);
        int inner = size - inset * 2;
        drawMarble(g2, x + inset, y + inset, inner, base);
        if (highlighted)
        {
            g2.setColor(new Color(255, 255, 255, 100));
            g2.fillOval(x + inset, y + inset, inner, inner);
            g2.setColor(Color.WHITE);
            g2.drawOval(x + 1, y + 1, size - 3, size - 3);
        }
    }

    /**
     * Draws a glossy marble using radial gradients and a specular highlight.
     *
     * @param g2   target graphics context
     * @param x    marble left edge in pixels
     * @param y    marble top edge in pixels
     * @param size marble diameter in pixels
     * @param base base color
     */
    public static void drawMarble(Graphics2D g2, int x, int y, int size, Color base)
    {
        float cx = x + size / 2f;
        float cy = y + size / 2f;
        float radius = size / 2f;

        Color highlight = blend(base, Color.WHITE, 0.55f);
        Color shadow = blend(base, Color.BLACK, 0.45f);

        RadialGradientPaint body = new RadialGradientPaint(
                new Point2D.Float(cx - radius * 0.35f, cy - radius * 0.35f),
                radius * 1.15f,
                new float[]{0f, 0.45f, 1f},
                new Color[]{highlight, base, shadow},
                MultipleGradientPaint.CycleMethod.NO_CYCLE);
        g2.setPaint(body);
        g2.fill(new Ellipse2D.Float(x, y, size, size));

        int spotW = Math.max(2, size / 4);
        RadialGradientPaint spec = new RadialGradientPaint(
                new Point2D.Float(cx - radius * 0.2f, cy - radius * 0.25f),
                spotW,
                new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, 200), new Color(255, 255, 255, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE);
        g2.setPaint(spec);
        g2.fillOval((int) (cx - radius * 0.45f), (int) (cy - radius * 0.5f), spotW, Math.max(2, size / 5));

        g2.setColor(new Color(0, 0, 0, 60));
        g2.drawOval(x, y, size - 1, size - 1);
    }

    /**
     * Draws a letter tile.
     * 
     * @param g2 target graphics context
     * @param x letter tile left edge in pixels
     * @param y letter tile top edge in pixels
     * @param size letter tile width and height in pixels
     * @param base base color
     * @param colorIndex palette index
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawLetterTile(Graphics2D g2, int x, int y, int size, Color base,
                                       int colorIndex, boolean highlighted)
    {
        int bevel = Math.max(1, size / 16);

        g2.setColor(FRAME_MID);
        g2.fillRect(x, y, size, size);

        g2.setColor(FRAME_LIGHT);
        g2.drawLine(x, y, x + size - 1, y);
        g2.drawLine(x, y, x, y + size - 1);
        if (bevel > 1)
        {
            g2.drawLine(x + 1, y + 1, x + size - 2, y + 1);
            g2.drawLine(x + 1, y + 1, x + 1, y + size - 2);
        }

        g2.setColor(FRAME_DARK);
        g2.drawLine(x, y + size - 1, x + size - 1, y + size - 1);
        g2.drawLine(x + size - 1, y, x + size - 1, y + size - 1);
        if (bevel > 1)
        {
            g2.drawLine(x + 1, y + size - 2, x + size - 2, y + size - 2);
            g2.drawLine(x + size - 2, y + 1, x + size - 2, y + size - 2);
        }

        int innerX = x + bevel;
        int innerY = y + bevel;
        int innerSize = size - bevel * 2;
        g2.setColor(base);
        g2.fillRect(innerX, innerY, innerSize, innerSize);

        char letter = GameSettings.letterForColorIndex(colorIndex);
        int fontSize = Math.max(10, (int) (innerSize * 0.92));
        Font font = new Font(Font.SERIF, Font.BOLD, fontSize);
        g2.setFont(font);
        g2.setColor(Color.BLACK);
        FontMetrics fm = g2.getFontMetrics();
        String text = String.valueOf(letter);
        int tx = innerX + (innerSize - fm.stringWidth(text)) / 2;
        int ty = innerY + (innerSize - fm.getHeight()) / 2 + fm.getAscent() - fm.getLeading() / 2;
        g2.drawString(text, tx, ty);

        drawHighlight(g2, x, y, size, innerX, innerY, innerSize, highlighted);
    }

    /** Below this tile size (px), Modern skin skips the deboss shadow for readability. */
    private static final int MODERN_TEXT_DEBOSS_MIN_SIZE = 26;

    /**
     * Draws a modern tile.
     * 
     * @param g2 target graphics context
     * @param x modern tile left edge in pixels
     * @param y modern tile top edge in pixels
     * @param size modern tile width and height in pixels
     * @param base base color
     * @param colorIndex palette index
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawModernTile(Graphics2D g2, int x, int y, int size, Color base,
                                       int colorIndex, boolean highlighted)
    {
        int inset = Math.max(1, size / 12);
        int tx = x + inset;
        int ty = y + inset;
        int tw = size - inset * 2;
        int th = size - inset * 2;
        int arc = Math.max(4, tw / 3);

        float cx = tx + tw * 0.38f;
        float cy = ty + th * 0.32f;
        RadialGradientPaint body = new RadialGradientPaint(
                new Point2D.Float(cx, cy),
                tw * 0.85f,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                        blend(base, Color.WHITE, 0.28f),
                        base,
                        blend(base, Color.BLACK, 0.38f)
                },
                MultipleGradientPaint.CycleMethod.NO_CYCLE);
        g2.setPaint(body);
        g2.fillRoundRect(tx, ty, tw, th, arc, arc);

        GradientPaint topSheen = new GradientPaint(
                tx, ty + 2, new Color(255, 255, 255, 55),
                tx, ty + th / 6, new Color(255, 255, 255, 0));
        g2.setPaint(topSheen);
        g2.fillRoundRect(tx + 2, ty + 2, tw - 4, Math.max(3, th / 6), arc / 4, arc / 4);

        g2.setColor(new Color(255, 255, 255, 45));
        g2.drawRoundRect(tx + 1, ty + 1, tw - 3, th - 3, arc, arc);

        g2.setColor(blend(base, Color.BLACK, 0.45f));
        g2.drawRoundRect(tx, ty, tw - 1, th - 1, arc, arc);

        char letter = GameSettings.letterForColorIndex(colorIndex);
        int fontSize = Math.max(10, (int) (th * 0.58));
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, fontSize);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        String text = String.valueOf(letter);
        int lx = tx + (tw - fm.stringWidth(text)) / 2;
        int ly = ty + (th - fm.getHeight()) / 2 + fm.getAscent() - fm.getLeading() / 2;

        Color deboss = blend(base, Color.BLACK, 0.55f);
        if (size >= MODERN_TEXT_DEBOSS_MIN_SIZE)
        {
            g2.setColor(new Color(deboss.getRed(), deboss.getGreen(), deboss.getBlue(), 200));
            g2.drawString(text, lx + 1, ly + 1);
            g2.setColor(new Color(deboss.getRed(), deboss.getGreen(), deboss.getBlue(), 230));
        }
        else
        {
            g2.setColor(Color.BLACK);
        }
        g2.drawString(text, lx, ly);

        if (highlighted)
        {
            g2.setColor(new Color(255, 255, 255, 100));
            g2.fillRoundRect(tx, ty, tw, th, arc, arc);
            g2.setColor(Color.WHITE);
            g2.drawRoundRect(x + 1, y + 1, size - 3, size - 3, arc + 2, arc + 2);
        }
    }

    /**
     * Draws a blockcraft tile.
     * 
     * @param g2 target graphics context
     * @param x blockcraft tile left edge in pixels
     * @param y blockcraft tile top edge in pixels
     * @param size blockcraft tile width and height in pixels
     * @param userTint user-defined tint color
     * @param colorIndex palette index
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawBlockcraft(Graphics2D g2, int x, int y, int size, Color userTint,
                                       int colorIndex, boolean highlighted)
    {
        int inset = Math.max(1, size / 18);
        int bx = x + inset;
        int by = y + inset;
        int bw = size - inset * 2;
        int bh = size - inset * 2;

        Color blockColor = blend(BLOCKCRAFT_BASE[colorIndex % BLOCKCRAFT_BASE.length], userTint, 0.55f);
        g2.setColor(blockColor);
        g2.fillRect(bx, by, bw, bh);

        drawBlockcraftFaceShading(g2, bx, by, bw, bh, blockColor);

        switch (colorIndex % 6)
        {
            case 0 -> drawLapisBlock(g2, bx, by, bw, bh, blockColor);
            case 1 -> drawRedstoneBlock(g2, bx, by, bw, bh, blockColor);
            case 2 -> drawEmeraldBlock(g2, bx, by, bw, bh, blockColor);
            case 3 -> drawGoldBlock(g2, bx, by, bw, bh, blockColor);
            case 4 -> drawDiamondBlock(g2, bx, by, bw, bh, blockColor);
            case 5 -> drawDirtBlock(g2, bx, by, bw, bh, blockColor);
        }

        g2.setColor(new Color(0, 0, 0, 90));
        g2.drawRect(bx, by, bw - 1, bh - 1);

        drawHighlight(g2, x, y, size, bx, by, Math.min(bw, bh), highlighted);
    }

    /**
     * Draws the shading for a blockcraft tile face.
     * 
     * @param g2 target graphics context
     * @param x blockcraft tile left edge in pixels
     * @param y blockcraft tile top edge in pixels
     * @param w blockcraft tile width in pixels
     * @param h blockcraft tile height in pixels
     * @param base base color
     */
    private static void drawBlockcraftFaceShading(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        int edge = Math.max(1, w / 10);
        g2.setColor(blend(base, Color.WHITE, 0.22f));
        g2.fillRect(x, y, w, edge);
        g2.setColor(blend(base, Color.BLACK, 0.18f));
        g2.fillRect(x, y, edge, h);
        g2.setColor(blend(base, Color.BLACK, 0.28f));
        g2.fillRect(x + w - edge, y, edge, h);
        g2.fillRect(x, y + h - edge, w, edge);
    }

    /**
     * Draws a lapis block.
     * 
     * @param g2 target graphics context
     * @param x lapis block left edge in pixels
     * @param y lapis block top edge in pixels
     * @param w lapis block width in pixels
     * @param h lapis block height in pixels
     * @param base base color
     */
    private static void drawLapisBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        int cell = Math.max(2, w / 8);
        for (int row = 0; row < 8; row++)
        {
            for (int col = 0; col < 8; col++)
            {
                if ((row + col) % 3 == 0)
                {
                    g2.setColor(blend(base, Color.BLACK, 0.22f));
                    g2.fillRect(x + col * cell, y + row * cell, cell, cell);
                }
            }
        }
        Color fleck = blend(base, new Color(255, 220, 120), 0.45f);
        g2.setColor(fleck);
        int dot = Math.max(1, w / 14);
        g2.fillRect(x + w / 4, y + h / 3, dot, dot);
        g2.fillRect(x + w * 2 / 3, y + h / 2, dot, dot);
    }

    /**
     * Draws a redstone block.
     * 
     * @param g2 target graphics context
     * @param x redstone block left edge in pixels
     * @param y redstone block top edge in pixels
     * @param w redstone block width in pixels
     * @param h redstone block height in pixels
     * @param base base color
     */
    private static void drawRedstoneBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        g2.setColor(blend(base, Color.BLACK, 0.35f));
        for (int i = 0; i < 4; i++)
        {
            g2.fillRect(x, y + i * h / 4, w, Math.max(1, h / 16));
        }
        g2.setColor(blend(base, Color.WHITE, 0.45f));
        int dot = Math.max(2, w / 10);
        g2.fillRect(x + w / 5, y + h / 4, dot, dot);
        g2.fillRect(x + w / 2, y + h / 2, dot, dot);
        g2.fillRect(x + w * 3 / 4, y + h * 2 / 3, dot, dot);
    }

    /**
     * Draws an emerald block.
     * 
     * @param g2 target graphics context
     * @param x emerald block left edge in pixels
     * @param y emerald block top edge in pixels
     * @param w emerald block width in pixels
     * @param h emerald block height in pixels
     * @param base base color
     */
    private static void drawEmeraldBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        Color darkFacet = withAlpha(blend(base, Color.BLACK, 0.35f), 100);
        g2.setColor(darkFacet);
        int cx = x + w / 2;
        int cy = y + h / 2;
        g2.drawLine(cx, y + h / 6, cx, y + h * 5 / 6);
        g2.drawLine(x + w / 6, cy, x + w * 5 / 6, cy);
        g2.setColor(withAlpha(blend(base, Color.WHITE, 0.35f), 90));
        g2.fillRect(cx - 1, y + h / 4, 2, h / 2);
    }

    /**
     * Draws a gold block.
     * 
     * @param g2 target graphics context
     * @param x gold block left edge in pixels
     * @param y gold block top edge in pixels
     * @param w gold block width in pixels
     * @param h gold block height in pixels
     * @param base base color
     */
    private static void drawGoldBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        for (int band = 1; band <= 3; band++)
        {
            int by = y + band * h / 4;
            g2.setColor(band % 2 == 0 ? blend(base, Color.WHITE, 0.35f) : blend(base, Color.BLACK, 0.2f));
            g2.fillRect(x + w / 8, by, w * 3 / 4, Math.max(1, h / 14));
        }
    }

    /**
     * Draws a diamond block.
     * 
     * @param g2 target graphics context
     * @param x diamond block left edge in pixels
     * @param y diamond block top edge in pixels
     * @param w diamond block width in pixels
     * @param h diamond block height in pixels
     * @param base base color
     */
    private static void drawDiamondBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        g2.setColor(withAlpha(blend(base, Color.WHITE, 0.65f), 200));
        int s = Math.max(2, w / 10);
        g2.fillRect(x + w / 2 - s / 2, y + h / 5, s, s);
        g2.fillRect(x + w / 4, y + h / 2, s, s);
        g2.fillRect(x + w * 3 / 5, y + h * 3 / 5, s, s);
        g2.setColor(withAlpha(blend(base, Color.WHITE, 0.35f), 80));
        g2.fillRect(x + w / 3, y + h / 3, w / 3, h / 3);
    }

    /**
     * Draws a dirt block.
     * 
     * @param g2 target graphics context
     * @param x dirt block left edge in pixels
     * @param y dirt block top edge in pixels
     * @param w dirt block width in pixels
     * @param h dirt block height in pixels
     * @param base base color
     */
    private static void drawDirtBlock(Graphics2D g2, int x, int y, int w, int h, Color base)
    {
        g2.setColor(blend(base, Color.BLACK, 0.3f));
        for (int row = 0; row < 5; row++)
        {
            int ry = y + h / 6 + row * h / 7;
            g2.fillRect(x + w / 10, ry, w * 4 / 5, Math.max(1, h / 18));
        }
        g2.setColor(blend(base, Color.WHITE, 0.15f));
        g2.fillRect(x, y, w, Math.max(2, h / 6));
    }

    /**
     * Draws a brick tile.
     * 
     * @param g2 target graphics context
     * @param x brick tile left edge in pixels
     * @param y brick tile top edge in pixels
     * @param size brick tile width and height in pixels
     * @param base base color
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawBrick(Graphics2D g2, int x, int y, int size, Color base, boolean highlighted)
    {
        int inset = Math.max(1, size / 10);
        int bx = x + inset;
        int by = y + inset;
        int bw = size - inset * 2;
        int bh = size - inset * 2;
        int arc = Math.max(3, size / 7);

        GradientPaint body = new GradientPaint(bx, by, blend(base, Color.WHITE, 0.18f),
                bx + bw, by + bh, blend(base, Color.BLACK, 0.15f));
        g2.setPaint(body);
        g2.fillRoundRect(bx, by, bw, bh, arc, arc);

        int stud = Math.max(3, Math.min(bw, bh) / 5);
        int margin = Math.max(stud / 2, Math.min(bw, bh) / 7);
        drawStud(g2, base, bx + margin, by + margin, stud);
        drawStud(g2, base, bx + bw - margin - stud, by + margin, stud);
        drawStud(g2, base, bx + margin, by + bh - margin - stud, stud);
        drawStud(g2, base, bx + bw - margin - stud, by + bh - margin - stud, stud);

        g2.setColor(blend(base, Color.BLACK, 0.28f));
        g2.drawRoundRect(bx, by, bw - 1, bh - 1, arc, arc);

        drawHighlight(g2, x, y, size, bx, by, Math.min(bw, bh), highlighted);
    }

    /**
     * Draws a stud for a brick tile.
     * 
     * @param g2 target graphics context
     * @param base base color
     * @param sx stud left edge in pixels
     * @param sy stud top edge in pixels
     * @param stud stud diameter in pixels
     */
    private static void drawStud(Graphics2D g2, Color base, int sx, int sy, int stud)
    {
        g2.setColor(blend(base, Color.WHITE, 0.45f));
        g2.fillOval(sx, sy, stud, stud);
        g2.setColor(blend(base, Color.BLACK, 0.15f));
        g2.drawOval(sx, sy, stud - 1, stud - 1);
    }

    /**
     * Draws a shape tile.
     * 
     * @param g2 target graphics context
     * @param x shape tile left edge in pixels
     * @param y shape tile top edge in pixels
     * @param size shape tile width and height in pixels
     * @param base base color
     * @param colorIndex palette index
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawShapeTile(Graphics2D g2, int x, int y, int size, Color base,
                                      int colorIndex, boolean highlighted)
    {
        int pad = Math.max(2, size / 8);
        float cx = x + size / 2f;
        float cy = y + size / 2f;
        float radius = size / 2f - pad;
        float stroke = Math.max(1.2f, size / 14f);

        g2.setColor(base);
        GeneralPath shape = shapePath(colorIndex, cx, cy, radius);
        g2.fill(shape);

        g2.setStroke(new BasicStroke(stroke));
        g2.setColor(blend(base, Color.BLACK, 0.55f));
        g2.draw(shape);

        if (highlighted)
        {
            g2.setColor(new Color(255, 255, 255, 90));
            g2.fill(shape);
            drawSelectionCellBorder(g2, x, y, size);
        }
    }

    /**
     * Generates a path for a shape tile.
     * 
     * @param colorIndex palette index
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param radius radius of the shape
     * @return path for the shape
     */
    private static GeneralPath shapePath(int colorIndex, float cx, float cy, float radius)
    {
        return switch (colorIndex % 6)
        {
            case 0 -> squarePath(cx, cy, radius);
            case 1 -> circlePath(cx, cy, radius);
            case 2 -> trianglePath(cx, cy, radius);
            case 3 -> starPath(cx, cy, radius, radius * 0.45f, 5);
            case 4 -> diamondPath(cx, cy, radius);
            default -> hexagonPath(cx, cy, radius);
        };
    }

    /**
     * Generates a path for a square shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param r radius of the square
     * @return path for the square
     */
    private static GeneralPath squarePath(float cx, float cy, float r)
    {
        GeneralPath path = new GeneralPath();
        path.moveTo(cx - r, cy - r);
        path.lineTo(cx + r, cy - r);
        path.lineTo(cx + r, cy + r);
        path.lineTo(cx - r, cy + r);
        path.closePath();
        return path;
    }

    /**
     * Generates a path for a circle shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param r radius of the circle
     * @return path for the circle
     */
    private static GeneralPath circlePath(float cx, float cy, float r)
    {
        GeneralPath path = new GeneralPath();
        path.append(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2), false);
        return path;
    }

    /**
     * Generates a path for a triangle shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param r radius of the triangle
     * @return path for the triangle
     */
    private static GeneralPath trianglePath(float cx, float cy, float r)
    {
        GeneralPath path = new GeneralPath();
        path.moveTo(cx, cy - r);
        path.lineTo(cx + r, cy + r * 0.85f);
        path.lineTo(cx - r, cy + r * 0.85f);
        path.closePath();
        return path;
    }

    /**
     * Generates a path for a diamond shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param r radius of the diamond
     * @return path for the diamond
     */
    private static GeneralPath diamondPath(float cx, float cy, float r)
    {
        GeneralPath path = new GeneralPath();
        path.moveTo(cx, cy - r);
        path.lineTo(cx + r, cy);
        path.lineTo(cx, cy + r);
        path.lineTo(cx - r, cy);
        path.closePath();
        return path;
    }

    /**
     * Generates a path for a hexagon shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param r radius of the hexagon
     * @return path for the hexagon
     */
    private static GeneralPath hexagonPath(float cx, float cy, float r)
    {
        GeneralPath path = new GeneralPath();
        for (int i = 0; i < 6; i++)
        {
            double angle = Math.PI / 3 * i - Math.PI / 6;
            float px = cx + (float) (Math.cos(angle) * r);
            float py = cy + (float) (Math.sin(angle) * r);
            if (i == 0)
            {
                path.moveTo(px, py);
            }
            else
            {
                path.lineTo(px, py);
            }
        }
        path.closePath();
        return path;
    }

    /**
     * Generates a path for a star shape.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param outerR radius of the outer circle
     * @param innerR radius of the inner circle
     * @param points number of points in the star
     * @return path for the star
     */
    private static GeneralPath starPath(float cx, float cy, float outerR, float innerR, int points)
    {
        GeneralPath path = new GeneralPath();
        for (int i = 0; i < points * 2; i++)
        {
            double angle = Math.PI * i / points - Math.PI / 2;
            float r = (i % 2 == 0) ? outerR : innerR;
            float px = cx + (float) (Math.cos(angle) * r);
            float py = cy + (float) (Math.sin(angle) * r);
            if (i == 0)
            {
                path.moveTo(px, py);
            }
            else
            {
                path.lineTo(px, py);
            }
        }
        path.closePath();
        return path;
    }

    /**
     * Draws a highlight for a tile.
     * 
     * @param g2 target graphics context
     * @param x tile left edge in pixels
     * @param y tile top edge in pixels
     * @param size tile width and height in pixels
     * @param innerX inner tile left edge in pixels
     * @param innerY inner tile top edge in pixels
     * @param innerSize inner tile width and height in pixels
     * @param highlighted whether to draw a selection overlay
     */
    private static void drawHighlight(Graphics2D g2, int x, int y, int size,
                                      int innerX, int innerY, int innerSize, boolean highlighted)
    {
        if (!highlighted)
        {
            return;
        }
        g2.setColor(new Color(255, 255, 255, 90));
        g2.fillRect(innerX, innerY, innerSize, innerSize);
        drawSelectionCellBorder(g2, x, y, size);
    }

    /**
     * Draws the per-cell white selection border used by Bricks, Shapes, and similar skins.
     */
    private static void drawSelectionCellBorder(Graphics2D g2, int x, int y, int size)
    {
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRect(x + 1, y + 1, size - 3, size - 3);
    }

    /**
     * Blends two colors with a given ratio.
     * 
     * @param a first color
     * @param b second color
     * @param ratio blending ratio
     * @return blended color
     */
    private static Color blend(Color a, Color b, float ratio)
    {
        ratio = Math.max(0f, Math.min(1f, ratio));
        int r = (int) (a.getRed() * (1 - ratio) + b.getRed() * ratio);
        int g = (int) (a.getGreen() * (1 - ratio) + b.getGreen() * ratio);
        int bl = (int) (a.getBlue() * (1 - ratio) + b.getBlue() * ratio);
        return new Color(r, g, bl);
    }

    /**
     * Adds alpha to a color.
     * 
     * @param color color to add alpha to
     * @param alpha alpha value
     * @return color with alpha
     */
    private static Color withAlpha(Color color, int alpha)
    {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    /**
     * Draws a single selection outline around the perimeter of a highlighted group.
     * Used by the Gems skin to avoid doubled per-cell borders.
     *
     * @param g2       target graphics context
     * @param group    highlighted tile group
     * @param offsetX  board left edge in pixels
     * @param offsetY  board top edge in pixels
     * @param cellSize cell width and height in pixels
     * @param settings active game settings (skin)
     */
    public static void drawSelectionOutline(Graphics2D g2, Board.Group group,
                                            int offsetX, int offsetY, int cellSize,
                                            GameSettings settings)
    {
        if (group == null || group.points().isEmpty())
        {
            return;
        }

        if (settings.skin() != GameSettings.Skin.GEMS)
        {
            return;
        }

        applySelectionOutlineStyle(g2, cellSize);

        if (group.points().size() == 1)
        {
            Board.Point p = group.points().get(0);
            int px = offsetX + p.x() * cellSize;
            int py = offsetY + p.y() * cellSize;
            g2.drawRoundRect(px + 1, py + 1, cellSize - 3, cellSize - 3, 4, 4);
            return;
        }

        Set<Long> cells = new HashSet<>();
        for (Board.Point p : group.points())
        {
            cells.add(cellKey(p.x(), p.y()));
        }
        drawMergedSelectionOutline(g2, group, cells, offsetX, offsetY, cellSize);
    }

    /**
     * Draws a merged selection outline for a multi-cell group.
     * 
     * @param g2 target graphics context
     * @param group highlighted tile group
     * @param cells cells in the group
     * @param offsetX board left edge in pixels
     * @param offsetY board top edge in pixels
     * @param cellSize cell width and height in pixels
     */
    private static void drawMergedSelectionOutline(Graphics2D g2, Board.Group group, Set<Long> cells,
                                                   int offsetX, int offsetY, int cellSize)
    {
        Map<Integer, List<int[]>> topEdges = new HashMap<>();
        Map<Integer, List<int[]>> bottomEdges = new HashMap<>();
        Map<Integer, List<int[]>> leftEdges = new HashMap<>();
        Map<Integer, List<int[]>> rightEdges = new HashMap<>();

        // Collect exposed edges per side
        for (Board.Point p : group.points())
        {
            int gx = p.x();
            int gy = p.y();
            if (!cells.contains(cellKey(gx, gy - 1)))
            {
                addRange(topEdges, gy, gx, gx + 1);
            }
            if (!cells.contains(cellKey(gx, gy + 1)))
            {
                addRange(bottomEdges, gy + 1, gx, gx + 1);
            }
            if (!cells.contains(cellKey(gx - 1, gy)))
            {
                addRange(leftEdges, gx, gy, gy + 1);
            }
            if (!cells.contains(cellKey(gx + 1, gy)))
            {
                addRange(rightEdges, gx + 1, gy, gy + 1);
            }
        }

        GeneralPath path = new GeneralPath();
        for (Map.Entry<Integer, List<int[]>> entry : topEdges.entrySet())
        {
            int py = offsetY + entry.getKey() * cellSize + 1;
            for (int[] range : mergeRanges(entry.getValue()))
            {
                int px0 = offsetX + range[0] * cellSize + 1;
                int px1 = offsetX + range[1] * cellSize - 2;
                path.moveTo(px0, py);
                path.lineTo(px1, py);
            }
        }
        for (Map.Entry<Integer, List<int[]>> entry : bottomEdges.entrySet())
        {
            int py = offsetY + entry.getKey() * cellSize - 2;
            for (int[] range : mergeRanges(entry.getValue()))
            {
                int px0 = offsetX + range[0] * cellSize + 1;
                int px1 = offsetX + range[1] * cellSize - 2;
                path.moveTo(px0, py);
                path.lineTo(px1, py);
            }
        }
        for (Map.Entry<Integer, List<int[]>> entry : leftEdges.entrySet())
        {
            int px = offsetX + entry.getKey() * cellSize + 1;
            for (int[] range : mergeRanges(entry.getValue()))
            {
                int py0 = offsetY + range[0] * cellSize + 1;
                int py1 = offsetY + range[1] * cellSize - 2;
                path.moveTo(px, py0);
                path.lineTo(px, py1);
            }
        }
        for (Map.Entry<Integer, List<int[]>> entry : rightEdges.entrySet())
        {
            int px = offsetX + entry.getKey() * cellSize - 2;
            for (int[] range : mergeRanges(entry.getValue()))
            {
                int py0 = offsetY + range[0] * cellSize + 1;
                int py1 = offsetY + range[1] * cellSize - 2;
                path.moveTo(px, py0);
                path.lineTo(px, py1);
            }
        }
        g2.draw(path);
    }

    /**
     * Adds a range to a map.
     * 
     * @param map map to add the range to
     * @param key key to add the range to
     * @param from from value
     * @param to to value
     */
    private static void addRange(Map<Integer, List<int[]>> map, int key, int from, int to)
    {
        map.computeIfAbsent(key, k -> new ArrayList<>()).add(new int[]{from, to});
    }

    /**
     * Merges a list of ranges.
     * 
     * @param ranges list of ranges to merge
     * @return merged list of ranges
     */
    private static List<int[]> mergeRanges(List<int[]> ranges)
    {
        if (ranges.isEmpty())
        {
            return List.of();
        }
        // Sort the ranges by their start values
        ranges.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        List<int[]> merged = new ArrayList<>();
        int[] current = ranges.get(0).clone();
        for (int i = 1; i < ranges.size(); i++)
        {
            int[] next = ranges.get(i);
            if (next[0] <= current[1])
            {
                current[1] = Math.max(current[1], next[1]);
            }
            else
            {
                merged.add(current);
                current = next.clone();
            }
        }
        merged.add(current);
        return merged;
    }

    /**
     * Applies the selection outline style.
     * 
     * @param g2 target graphics context
     * @param cellSize cell width and height in pixels
     * @param skin skin to apply the selection outline style to
     */
    private static void applySelectionOutlineStyle(Graphics2D g2, int cellSize)
    {
        g2.setColor(new Color(255, 255, 255, 160));
        g2.setStroke(new BasicStroke(Math.max(1f, cellSize / 20f)));
    }

    /**
     * Generates a unique key for a cell by combining the x and y coordinates into a single long value.
     * 
     * @param x cell x coordinate
     * @param y cell y coordinate
     * @return unique key for the cell
     */
    private static long cellKey(int x, int y)
    {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }
}
