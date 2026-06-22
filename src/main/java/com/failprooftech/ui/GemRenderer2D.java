package com.failprooftech.ui;

import java.awt.Composite;
import java.awt.Stroke;
import java.awt.Shape;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Bejeweled-style faceted gemstones with optional Y-axis spin animation.
 */
final class GemRenderer2D
{

    private GemRenderer2D()
    {
    }

    /**
     * Draws a faceted gem with optional Y-axis spin.
     *
     * @param g2           target graphics context
     * @param x            tile left edge in pixels
     * @param y            tile top edge in pixels
     * @param size         tile width and height in pixels
     * @param base         gem base color
     * @param colorIndex   palette index (selects gem shape)
     * @param highlighted  whether to draw a selection overlay
     * @param spinDegrees  Y-axis spin angle
     */
    static void draw(Graphics2D g2, int x, int y, int size, Color base,
                     int colorIndex, boolean highlighted, float spinDegrees)
    {
        AffineTransform savedTransform = g2.getTransform();
        Composite savedComposite = g2.getComposite();
        Stroke savedStroke = g2.getStroke();
        Shape savedClip = g2.getClip();

        g2.clipRect(x, y, size, size);

        float pad = Math.max(2f, size / 14f);
        float cx = x + size / 2f;
        float cy = y + size / 2f + size * 0.02f;
        float s = size / 2f - pad;

        float spinNorm = spinDegrees % 360f;
        if (spinNorm < 0f)
        {
            spinNorm += 360f;
        }

        // Drop shadow at rest pose
        if (spinNorm < 0.5f || spinNorm > 359.5f)
        {
            g2.setColor(new Color(0, 0, 0, 60));
            g2.fillOval((int) (cx - s * 0.82f + 1), (int) (cy - s * 0.35f + 2),
                    (int) (s * 1.64f), (int) (s * 0.55f));
        }

        float spinRad = (float) Math.toRadians(spinNorm);
        float cos = (float) Math.cos(spinRad);
        float sin = (float) Math.sin(spinRad);
        float scaleX = Math.max(0.1f, Math.abs(cos));
        float scaleY = 0.88f + 0.12f * scaleX;
        float frontWeight = smoothstep((cos + 1f) * 0.5f);

        float lightX = -0.55f + sin * 0.65f;
        float lightY = -0.65f;

        float sideBlend = 0f;
        if (scaleX < 0.42f)
        {
            sideBlend = 1f - (scaleX - 0.1f) / 0.32f;
            sideBlend = Math.max(0f, Math.min(1f, sideBlend));
        }

        // Squash horizontally to simulate Y-axis rotation
        g2.setTransform(savedTransform);
        g2.translate(cx, cy);
        g2.scale(scaleX, scaleY);
        g2.translate(-cx, -cy);

        // Faceted body by palette shape
        switch (colorIndex % 6)
        {
            case 0 -> drawShieldBrilliant(g2, cx, cy, s, base, lightX, lightY, frontWeight);
            case 1 -> drawSquareCushion(g2, cx, cy, s, base, lightX, lightY, frontWeight);
            case 2 -> drawTriangleCut(g2, cx, cy, s, base, lightX, lightY, frontWeight);
            case 3 -> drawDiamondBrilliant(g2, cx, cy, s, base, lightX, lightY, frontWeight);
            case 4 -> drawRoundBrilliant(g2, cx, cy, s, base, lightX, lightY, frontWeight);
            default -> drawHexCut(g2, cx, cy, s, base, lightX, lightY, frontWeight);
        }
        drawSpecular(g2, cx, cy, s, sin, frontWeight);

        // Edge profile when viewed from the side
        if (sideBlend > 0.02f)
        {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, sideBlend));
            drawEdgeProfile(g2, cx, cy, s, base, sin, frontWeight, colorIndex);
            g2.setComposite(savedComposite);
        }

        g2.setTransform(savedTransform);

        if (highlighted)
        {
            g2.setTransform(savedTransform);
            g2.setComposite(savedComposite);
            g2.setColor(new Color(255, 255, 255, 75));
            g2.fillRoundRect(x + 1, y + 1, size - 2, size - 2, 4, 4);
        }

        g2.setTransform(savedTransform);
        g2.setComposite(savedComposite);
        g2.setStroke(savedStroke);
        g2.setClip(savedClip);
    }

    /**
     * Draws the edge profile of a gem with the given color index.
     * This is the profile of the gem as seen from the side, used to 
     * simulate the gem's spin animation.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param sin sin value
     * @param frontWeight front weight (0.0 to 1.0)
     * @param colorIndex gem color index
     */
    private static void drawEdgeProfile(Graphics2D g2, float cx, float cy, float s, Color base,
                                        float sin, float frontWeight, int colorIndex)
    {
        float topExtent;
        float bottomExtent;
        switch (colorIndex % 6)
        {
            case 0 -> { topExtent = 0.84f; bottomExtent = 0.86f; } // shield blue
            case 1 -> { topExtent = 0.66f; bottomExtent = 0.74f; } // square red (table to pavilion)
            case 2 -> { topExtent = 0.92f; bottomExtent = 0.82f; } // triangle purple
            case 3 -> { topExtent = 0.92f; bottomExtent = 0.88f; } // diamond yellow
            case 4 -> { topExtent = 0.79f; bottomExtent = 0.82f; } // round cyan
            default -> { topExtent = 0.84f; bottomExtent = 0.80f; } // hex orange
        }

        float w = s * 0.2f;
        float topY = cy - topExtent * s;
        float height = (topExtent + bottomExtent) * s;
        float leftBright = facetBrightness(-0.8f, -0.6f, -1f, 0f, frontWeight, 0f);
        float rightBright = facetBrightness(-0.8f, -0.6f, 1f, 0f, frontWeight, 0f);
        Color left = lit(base, leftBright);
        Color right = lit(base, rightBright);
        GradientPaint edge = new GradientPaint(cx - w, cy, left, cx + w, cy, right);
        g2.setPaint(edge);
        g2.fill(new Ellipse2D.Float(cx - w, topY, w * 2f, height));

        g2.setColor(lit(base, 0.88f));
        float streakX = cx + sin * w * 0.35f;
        g2.fillRect((int) (streakX - 1), (int) (topY + height * 0.12f), 2, (int) (height * 0.55f));

        g2.setColor(lit(base, 0.18f));
        g2.draw(new Ellipse2D.Float(cx - w, topY, w * 2f, height));
    }

    /** Square cushion cut - Bejeweled red gem. */
    private static void drawSquareCushion(Graphics2D g2, float cx, float cy, float s, Color base,
                                          float lightX, float lightY, float frontWeight)
    {
        float top = cy - s * 0.76f;
        float tableBottom = cy - s * 0.14f;
        float girdle = cy + s * 0.1f;
        float bottom = cy + s * 0.8f;
        float half = s * 0.76f;
        float halfTable = s * 0.4f;

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, 0.85f, frontWeight, -0.1f)),
                cx - half * 0.65f, girdle,
                cx + half * 0.65f, girdle,
                cx + half * 0.5f, bottom,
                cx - half * 0.5f, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.35f, lightY, -0.85f, 0.55f, frontWeight, -0.08f)),
                cx - half, girdle,
                cx - half * 0.65f, girdle,
                cx - half * 0.5f, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.35f, lightY, 0.85f, 0.55f, frontWeight, -0.08f)),
                cx + half, girdle,
                cx + half * 0.65f, girdle,
                cx + half * 0.5f, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, 0.75f, frontWeight, -0.1f)),
                cx - half * 0.65f, girdle,
                cx + half * 0.65f, girdle,
                cx, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.4f, lightY, -0.75f, -0.05f, frontWeight, 0f)),
                cx - half, top + s * 0.06f,
                cx - halfTable, tableBottom,
                cx - halfTable, girdle,
                cx - half, girdle);

        fillPoly(g2, lit(base, facetBrightness(lightX + 0.4f, lightY, 0.75f, -0.05f, frontWeight, 0f)),
                cx + half, top + s * 0.06f,
                cx + halfTable, tableBottom,
                cx + halfTable, girdle,
                cx + half, girdle);

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY - 0.2f, 0f, -0.7f, frontWeight, 0.08f)),
                cx - halfTable, top + s * 0.08f,
                cx + halfTable, top + s * 0.08f,
                cx + halfTable, tableBottom,
                cx - halfTable, tableBottom);

        fillPolyGradient(g2, base, lightX, lightY - 0.25f, frontWeight, 0.94f, 0.74f,
                cx - halfTable * 0.92f, top + s * 0.1f,
                cx + halfTable * 0.92f, top + s * 0.1f,
                cx + halfTable * 0.92f, tableBottom - s * 0.02f,
                cx - halfTable * 0.92f, tableBottom - s * 0.02f);

        g2.setColor(withAlpha(lit(base, 0.92f), 100));
        g2.setStroke(new BasicStroke(Math.max(0.7f, s / 22f)));
        g2.drawLine((int) (cx - halfTable * 0.7f), (int) (top + s * 0.12f),
                (int) (cx - halfTable * 0.25f), (int) (top + s * 0.12f));

        fillGap(g2, base,
                cx - half, top + s * 0.06f,
                cx - halfTable, top + s * 0.08f,
                cx - halfTable, tableBottom);
        fillGap(g2, base,
                cx + half, top + s * 0.06f,
                cx + halfTable, top + s * 0.08f,
                cx + halfTable, tableBottom);
        fillGap(g2, base,
                cx - halfTable, tableBottom,
                cx + halfTable, tableBottom,
                cx + halfTable, girdle,
                cx - halfTable, girdle);
    }

    /**
     * Draws a round brilliant gem with the given color index.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawRoundBrilliant(Graphics2D g2, float cx, float cy, float s, Color base,
                                           float lightX, float lightY, float frontWeight)
    {
        float outerR = s * 0.9f;
        float girdleY = cy + s * 0.12f;
        float bottom = cy + s * 0.82f;
        int facets = 12;
        float girdleR = outerR * 0.82f;

        for (int i = 0; i < facets; i++)
        {
            double a0 = Math.PI * 2 * i / facets - Math.PI / 2;
            double a1 = Math.PI * 2 * (i + 1) / facets - Math.PI / 2;
            float mx = (float) Math.cos((a0 + a1) / 2);
            float my = (float) Math.sin((a0 + a1) / 2) * 0.55f + 0.45f;
            float bright = facetBrightness(lightX, lightY, mx, my, frontWeight, -0.06f);
            fillPoly(g2, lit(base, bright),
                    cx + (float) Math.cos(a0) * girdleR, girdleY + (float) Math.sin(a0) * girdleR * 0.18f,
                    cx + (float) Math.cos(a1) * girdleR, girdleY + (float) Math.sin(a1) * girdleR * 0.18f,
                    cx, bottom);
        }

        float innerR = s * 0.2f;
        for (int i = 0; i < facets; i++)
        {
            double a0 = Math.PI * 2 * i / facets - Math.PI / 2;
            double a1 = Math.PI * 2 * (i + 1) / facets - Math.PI / 2;
            float mx = (float) Math.cos((a0 + a1) / 2);
            float my = (float) Math.sin((a0 + a1) / 2);
            float bright = facetBrightness(lightX, lightY, mx, my, frontWeight, i % 2 == 0 ? 0.1f : -0.05f);
            fillPoly(g2, lit(base, bright),
                    cx, cy - s * 0.05f,
                    cx + (float) Math.cos(a0) * outerR, cy + (float) Math.sin(a0) * outerR * 0.88f,
                    cx + (float) Math.cos(a1) * outerR, cy + (float) Math.sin(a1) * outerR * 0.88f);
        }

        RadialGradientPaint table = new RadialGradientPaint(
                new Point2D.Float(cx + lightX * innerR * 0.4f, cy + lightY * innerR * 0.4f - s * 0.05f),
                innerR * 1.5f,
                new float[]{0f, 0.55f, 1f},
                new Color[]{lit(base, 0.98f), lit(base, 0.78f), lit(base, 0.52f)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE);
        g2.setPaint(table);
        g2.fill(new Ellipse2D.Float(cx - innerR, cy - s * 0.05f - innerR, innerR * 2, innerR * 2));

        g2.setColor(lit(base, 0.12f));
        g2.setStroke(new BasicStroke(Math.max(0.8f, s / 28f)));
        g2.draw(new Ellipse2D.Float(cx - outerR, cy - outerR * 0.88f, outerR * 2, outerR * 1.76f));
    }

    /**
     * Draws a triangle cut gem with the given color index.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawTriangleCut(Graphics2D g2, float cx, float cy, float s, Color base,
                                        float lightX, float lightY, float frontWeight)
    {
        float top = cy - s * 0.92f;
        float bottom = cy + s * 0.82f;
        float halfW = s * 0.92f;
        float band = cy - s * 0.08f;
        float girdle = cy + s * 0.05f;

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, 0.85f, frontWeight, -0.1f)),
                cx - halfW * 0.55f, girdle,
                cx + halfW * 0.55f, girdle,
                cx + halfW * 0.45f, bottom,
                cx - halfW * 0.45f, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, 0.8f, frontWeight, -0.12f)),
                cx - halfW * 0.35f, girdle,
                cx + halfW * 0.35f, girdle,
                cx, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX - 0.35f, lightY, -0.75f, 0.5f, frontWeight, -0.06f)),
                cx - halfW * 0.35f, girdle,
                cx - halfW * 0.55f, girdle,
                cx - halfW, bottom - s * 0.05f);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.35f, lightY, 0.75f, 0.5f, frontWeight, -0.06f)),
                cx + halfW * 0.35f, girdle,
                cx + halfW * 0.55f, girdle,
                cx + halfW, bottom - s * 0.05f);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.3f, lightY, -0.65f, 0.15f, frontWeight, 0f)),
                cx, top,
                cx - halfW * 0.55f, band,
                cx - halfW, bottom - s * 0.05f,
                cx - halfW * 0.35f, girdle);

        fillPoly(g2, lit(base, facetBrightness(lightX + 0.3f, lightY, 0.65f, 0.15f, frontWeight, 0f)),
                cx, top,
                cx + halfW * 0.55f, band,
                cx + halfW, bottom - s * 0.05f,
                cx + halfW * 0.35f, girdle);

        fillPolyGradient(g2, base, lightX, lightY - 0.15f, frontWeight, 0.92f, 0.62f,
                cx, top,
                cx - halfW * 0.38f, band,
                cx + halfW * 0.38f, band);

        strokePoly(g2, lit(base, 0.12f),
                cx, top,
                cx - halfW, bottom - s * 0.05f,
                cx + halfW, bottom - s * 0.05f);

        fillGap(g2, base,
                cx - halfW * 0.38f, band,
                cx + halfW * 0.38f, band,
                cx + halfW * 0.55f, girdle,
                cx - halfW * 0.55f, girdle);
        fillGap(g2, base,
                cx - halfW * 0.55f, girdle,
                cx - halfW * 0.45f, bottom,
                cx - halfW, bottom - s * 0.05f);
        fillGap(g2, base,
                cx + halfW * 0.55f, girdle,
                cx + halfW * 0.45f, bottom,
                cx + halfW, bottom - s * 0.05f);
    }

    /**
     * Draws a horizontal hexagon cut gem with the given color index.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawHexCut(Graphics2D g2, float cx, float cy, float s, Color base,
                                   float lightX, float lightY, float frontWeight)
    {
        float cy0 = cy - s * 0.02f;
        float rx = s * 0.86f;
        float ry = s * 0.82f;
        float[][] verts = hexVertsFlatTop(cx, cy0, rx, ry);
        float[][] table = hexVertsFlatTop(cx, cy0, rx * 0.5f, ry * 0.5f);

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, 0.42f, frontWeight, -0.05f)), flatten(verts));

        for (int i = 0; i < 6; i++)
        {
            int next = (i + 1) % 6;
            float mx = (verts[i][0] + verts[next][0]) / 2f - cx;
            float my = (verts[i][1] + verts[next][1]) / 2f - cy;
            float len = (float) Math.hypot(mx, my);
            if (len > 0.001f)
            {
                mx /= len;
                my /= len;
            }
            float bright = facetBrightness(lightX, lightY, mx, my, frontWeight, i % 2 == 0 ? 0.04f : -0.02f);
            fillPoly(g2, lit(base, bright),
                    table[i][0], table[i][1],
                    table[next][0], table[next][1],
                    verts[next][0], verts[next][1],
                    verts[i][0], verts[i][1]);
        }

        fillPolyGradient(g2, base, lightX, lightY - 0.1f, frontWeight, 0.92f, 0.68f, flatten(table));
        strokePoly(g2, lit(base, 0.12f), flatten(verts));
    }

    /**
     * Draws a diamond/rhombus brilliant gem with the given color index.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawDiamondBrilliant(Graphics2D g2, float cx, float cy, float s, Color base,
                                             float lightX, float lightY, float frontWeight)
    {
        float top = cy - s * 0.92f;
        float bottom = cy + s * 0.88f;
        float mid = cy - s * 0.02f;
        float halfW = s * 0.72f;
        float tableW = s * 0.36f;
        float girdle = cy + s * 0.08f;

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY + 0.25f, 0f, 0.85f, frontWeight, -0.08f)),
                cx, bottom,
                cx + halfW * 0.55f, girdle,
                cx, girdle + s * 0.05f,
                cx - halfW * 0.55f, girdle);

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY, 0f, -0.05f, frontWeight, -0.04f)),
                cx - halfW, mid,
                cx + halfW, mid,
                cx, mid - s * 0.06f);
        fillPoly(g2, lit(base, facetBrightness(lightX - 0.3f, lightY + 0.2f, -0.75f, 0.45f, frontWeight, -0.06f)),
                cx - halfW, mid,
                cx - halfW * 0.55f, girdle,
                cx, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX - 0.15f, lightY + 0.25f, -0.35f, 0.55f, frontWeight, -0.08f)),
                cx - halfW * 0.55f, girdle,
                cx, girdle + s * 0.05f,
                cx, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.3f, lightY + 0.2f, 0.75f, 0.45f, frontWeight, -0.06f)),
                cx + halfW, mid,
                cx + halfW * 0.55f, girdle,
                cx, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.15f, lightY + 0.25f, 0.35f, 0.55f, frontWeight, -0.08f)),
                cx + halfW * 0.55f, girdle,
                cx, girdle + s * 0.05f,
                cx, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.25f, lightY, -0.6f, -0.35f, frontWeight, 0f)),
                cx, top,
                cx - halfW, mid,
                cx - tableW, mid - s * 0.04f,
                cx, mid - s * 0.14f);

        fillPoly(g2, lit(base, facetBrightness(lightX + 0.25f, lightY, 0.6f, -0.35f, frontWeight, 0f)),
                cx, top,
                cx + halfW, mid,
                cx + tableW, mid - s * 0.04f,
                cx, mid - s * 0.14f);

        fillPolyGradient(g2, base, lightX, lightY - 0.15f, frontWeight, 0.94f, 0.7f,
                cx, top,
                cx + tableW, mid - s * 0.04f,
                cx - tableW, mid - s * 0.04f);

        fillGap(g2, base,
                cx - halfW, mid,
                cx + halfW, mid,
                cx + halfW * 0.55f, girdle,
                cx - halfW * 0.55f, girdle);
        fillGap(g2, base,
                cx - halfW, mid,
                cx - tableW, mid - s * 0.04f,
                cx - halfW * 0.55f, girdle);
        fillGap(g2, base,
                cx + halfW, mid,
                cx + tableW, mid - s * 0.04f,
                cx + halfW * 0.55f, girdle);
        fillGap(g2, base,
                cx - tableW, mid - s * 0.04f,
                cx + tableW, mid - s * 0.04f,
                cx, mid + s * 0.025f);

        g2.setColor(lit(base, 0.18f));
        g2.setStroke(new BasicStroke(Math.max(0.8f, s / 12f)));
        g2.drawLine((int) (cx - halfW), (int) mid, (int) (cx + halfW), (int) mid);
        strokePoly(g2, lit(base, 0.12f),
                cx, top,
                cx + halfW, mid,
                cx, bottom,
                cx - halfW, mid);
    }

    /**
     * Draws a shield brilliant gem with the given color index.
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawShieldBrilliant(Graphics2D g2, float cx, float cy, float s, Color base,
                                            float lightX, float lightY, float frontWeight)
    {
        float top = cy - s * 0.84f;
        float crownMid = cy - s * 0.34f;
        float shoulderY = cy - s * 0.02f;
        float girdleY = cy + s * 0.1f;
        float bottom = cy + s * 0.86f;
        float topHalf = s * 0.46f;
        float shoulderHalf = s * 0.84f;
        float tableHalf = s * 0.26f;

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.35f, lightY + 0.2f, -0.55f, 0.55f, frontWeight, -0.06f)),
                cx - shoulderHalf * 0.5f, girdleY,
                cx - shoulderHalf, shoulderY,
                cx, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX + 0.35f, lightY + 0.2f, 0.55f, 0.55f, frontWeight, -0.06f)),
                cx + shoulderHalf * 0.5f, girdleY,
                cx + shoulderHalf, shoulderY,
                cx, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX, lightY + 0.35f, 0f, 0.75f, frontWeight, -0.12f)),
                cx, girdleY + s * 0.02f,
                cx - shoulderHalf * 0.46f, girdleY,
                cx + shoulderHalf * 0.46f, girdleY);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.35f, lightY + 0.15f, -0.7f, 0.35f, frontWeight, -0.06f)),
                cx - shoulderHalf * 0.46f, girdleY,
                cx - shoulderHalf, shoulderY,
                cx - shoulderHalf * 0.5f, girdleY);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.35f, lightY + 0.15f, 0.7f, 0.35f, frontWeight, -0.06f)),
                cx + shoulderHalf * 0.46f, girdleY,
                cx + shoulderHalf, shoulderY,
                cx + shoulderHalf * 0.5f, girdleY);
        fillPoly(g2, lit(base, facetBrightness(lightX - 0.15f, lightY + 0.3f, -0.35f, 0.65f, frontWeight, -0.1f)),
                cx, girdleY,
                cx - shoulderHalf * 0.46f, girdleY,
                cx, bottom);
        fillPoly(g2, lit(base, facetBrightness(lightX + 0.15f, lightY + 0.3f, 0.35f, 0.65f, frontWeight, -0.1f)),
                cx, girdleY,
                cx + shoulderHalf * 0.46f, girdleY,
                cx, bottom);

        fillPoly(g2, lit(base, facetBrightness(lightX - 0.45f, lightY - 0.1f, -0.75f, -0.15f, frontWeight, 0.04f)),
                cx - topHalf, top,
                cx - shoulderHalf, shoulderY,
                cx - tableHalf, crownMid,
                cx, crownMid - s * 0.1f);

        fillPoly(g2, lit(base, facetBrightness(lightX + 0.45f, lightY - 0.1f, 0.75f, -0.15f, frontWeight, -0.02f)),
                cx + topHalf, top,
                cx + shoulderHalf, shoulderY,
                cx + tableHalf, crownMid,
                cx, crownMid - s * 0.1f);

        fillPolyGradient(g2, base, lightX, lightY - 0.2f, frontWeight, 0.95f, 0.72f,
                cx - topHalf, top,
                cx + topHalf, top,
                cx + tableHalf, crownMid,
                cx - tableHalf, crownMid);

        fillGap(g2, base,
                cx - tableHalf, crownMid,
                cx + tableHalf, crownMid,
                cx + shoulderHalf * 0.46f, girdleY,
                cx - shoulderHalf * 0.46f, girdleY);
        fillGap(g2, base,
                cx - shoulderHalf, shoulderY,
                cx - tableHalf, crownMid,
                cx - shoulderHalf * 0.46f, girdleY);
        fillGap(g2, base,
                cx + shoulderHalf, shoulderY,
                cx + tableHalf, crownMid,
                cx + shoulderHalf * 0.46f, girdleY);
        fillGap(g2, base,
                cx, top,
                cx - shoulderHalf, shoulderY,
                cx - topHalf, crownMid);
        fillGap(g2, base,
                cx, top,
                cx + shoulderHalf, shoulderY,
                cx + topHalf, crownMid);
        fillGap(g2, base,
                cx - shoulderHalf * 0.5f, girdleY,
                cx - shoulderHalf * 0.46f, girdleY,
                cx, bottom);
        fillGap(g2, base,
                cx + shoulderHalf * 0.5f, girdleY,
                cx + shoulderHalf * 0.46f, girdleY,
                cx, bottom);

        g2.setColor(lit(base, 0.14f));
        g2.setStroke(new BasicStroke(Math.max(0.8f, s / 14f)));
        strokePoly(g2, lit(base, 0.14f),
                cx - topHalf, top,
                cx + topHalf, top,
                cx + shoulderHalf, shoulderY,
                cx, bottom,
                cx - shoulderHalf, shoulderY);
    }

    /**
     * Draws a specular highlight on a gem (i.e. a shiny spot on the gem).
     * 
     * @param g2 target graphics context
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param s gem size in pixels
     * @param sin sin value
     * @param frontWeight front weight (0.0 to 1.0)
     */
    private static void drawSpecular(Graphics2D g2, float cx, float cy, float s,
                                     float sin, float frontWeight)
    {
        float spotW = Math.max(2f, s / 3.2f);
        float spotH = Math.max(1f, s / 5.5f);
        float hx = cx - s * 0.26f + sin * s * 0.24f;
        float hy = cy - s * 0.42f;
        int alpha = (int) (150 + frontWeight * 70);
        g2.setColor(new Color(255, 255, 255, alpha));
        g2.fillOval((int) hx, (int) hy, (int) spotW, (int) spotH);
        g2.setColor(new Color(255, 255, 255, alpha / 3));
        g2.fillOval((int) (hx + spotW * 0.35f), (int) (hy + spotH * 1.6f),
                (int) (spotW * 0.4f), (int) (spotH * 0.5f));
    }

    /**
     * Calculates the vertices of a flat-top hexagon. This is used to draw the horizontal hexagon cut gem.
     * 
     * @param cx center x coordinate
     * @param cy center y coordinate
     * @param rx radius in x direction
     * @param ry radius in y direction
     * @return vertices of the hexagon
     */
    private static float[][] hexVertsFlatTop(float cx, float cy, float rx, float ry)
    {
        float[][] v = new float[6][2];
        for (int i = 0; i < 6; i++)
        {
            double angle = Math.PI / 6.0 + Math.PI / 3.0 * i;
            v[i][0] = cx + (float) Math.cos(angle) * rx;
            v[i][1] = cy + (float) Math.sin(angle) * ry;
        }
        return v;
    }

    /**
     * Flattens the vertices of a polygon into a single array.
     * 
     * @param verts vertices of the polygon
     * @return flattened vertices
     */
    private static float[] flatten(float[][] verts)
    {
        float[] flat = new float[verts.length * 2];
        for (int i = 0; i < verts.length; i++)
        {
            flat[i * 2] = verts[i][0];
            flat[i * 2 + 1] = verts[i][1];
        }
        return flat;
    }

    /**
     * Fills a polygon with a gradient based on the light source position.
     * 
     * @param g2 target graphics context
     * @param base gem base color
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     * @param brightTop brightness of the top of the polygon
     * @param brightBottom brightness of the bottom of the polygon
     * @param coords coordinates of the polygon
     */
    private static void fillPolyGradient(Graphics2D g2, Color base, float lightX, float lightY,
                                         float frontWeight, float brightTop, float brightBottom,
                                         float... coords)
    {
        GeneralPath path = pathFromCoords(coords);
        Rectangle2D bounds = path.getBounds2D();
        Color top = lit(base, facetBrightness(lightX, lightY, 0f, -1f, frontWeight, brightTop - 0.5f));
        Color bottom = lit(base, facetBrightness(lightX, lightY, 0f, 1f, frontWeight, brightBottom - 0.5f));
        g2.setPaint(new GradientPaint(
                (float) bounds.getCenterX(), (float) bounds.getMinY(), top,
                (float) bounds.getCenterX(), (float) bounds.getMaxY(), bottom));
        g2.fill(path);
    }

    /**
     * Fills a facet gap with a dark opaque shade of the gem color.
     * 
     * @param g2 target graphics context
     * @param base gem base color
     * @param coords coordinates of the polygon
     */
    private static void fillGap(Graphics2D g2, Color base, float... coords)
    {
        fillPoly(g2, lit(base, 0.22f), coords);
    }

    /**
     * Fills a polygon with a solid color.
     * 
     * @param g2 target graphics context
     * @param color color of the polygon
     * @param coords coordinates of the polygon
     */
    private static void fillPoly(Graphics2D g2, Color color, float... coords)
    {
        GeneralPath path = pathFromCoords(coords);
        g2.setColor(color);
        g2.fill(path);
    }

    /**
     * Strokes a polygon with a solid color.
     * 
     * @param g2 target graphics context
     * @param color color of the polygon
     * @param coords coordinates of the polygon
     */
    private static void strokePoly(Graphics2D g2, Color color, float... coords)
    {
        GeneralPath path = pathFromCoords(coords);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(0.9f));
        g2.draw(path);
    }

    /**
     * Creates a general path from a list of coordinates.
     * 
     * @param coords coordinates of the polygon
     * @return general path
     */
    private static GeneralPath pathFromCoords(float... coords)
    {
        GeneralPath path = new GeneralPath();
        path.moveTo(coords[0], coords[1]);
        for (int i = 2; i < coords.length; i += 2)
        {
            path.lineTo(coords[i], coords[i + 1]);
        }
        path.closePath();
        return path;
    }

    /**
     * Calculates the brightness of a facet based on the light source position and the normal vector.
     * 
     * @param lightX light x coordinate
     * @param lightY light y coordinate
     * @param nx normal x coordinate
     * @param ny normal y coordinate
     * @param frontWeight front weight (0.0 to 1.0)
     * @param bias bias (0.0 to 1.0)
     * @return brightness of the facet
     */
    private static float facetBrightness(float lightX, float lightY, float nx, float ny,
                                         float frontWeight, float bias)
    {
        float len = (float) Math.hypot(nx, ny);
        if (len > 0.001f)
        {
            nx /= len;
            ny /= len;
        }
        float dot = nx * lightX + ny * lightY;
        float frontBright = 0.42f + dot * 0.38f + bias;
        float backBright = 0.38f + (1f - frontBright) * 0.35f;
        float bright = frontBright * frontWeight + backBright * (1f - frontWeight);
        return Math.max(0.12f, Math.min(0.96f, bright));
    }

    /**
     * Smooths a value between 0 and 1.
     * 
     * @param t value to smooth
     * @return smoothed value
     */
    private static float smoothstep(float t)
    {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /**
     * Calculates the lit color of a gem based on the base color and the brightness.
     * 
     * @param base base color
     * @param brightness brightness (0.0 to 1.0)
     * @return lit color
     */
    private static Color lit(Color base, float brightness)
    {
        brightness = Math.max(0f, Math.min(1f, brightness));
        if (brightness >= 0.5f)
        {
            float t = (brightness - 0.5f) * 2f;
            return blend(base, Color.WHITE, t * 0.82f);
        }
        float t = (0.5f - brightness) * 2f;
        return blend(base, Color.BLACK, t * 0.62f);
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
}
