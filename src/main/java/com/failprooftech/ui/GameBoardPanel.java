package com.failprooftech.ui;

import com.failprooftech.model.Board;
import com.failprooftech.model.GameSettings;
import com.failprooftech.ui.animation.BoardMoveAnimator;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.AffineTransform;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Swing panel that renders the game board and handles tile selection input.
 */
public final class GameBoardPanel extends JPanel
{

    private Board board;
    private GameSettings settings;
    private Board.Group highlightedGroup;
    private Consumer<Board.Group> onGroupConfirmed;
    private Runnable onSelectionCleared;
    private Runnable onSelectionChanged;

    private final BoardMoveAnimator animator = new BoardMoveAnimator();
    private Timer animationRepaintTimer;
    private Timer selectionAnimationTimer;
    private float selectionAnimationAngle;
    private long selectionAnimationLastNanos;
    private final Set<Board.Group> coastingGroups = new HashSet<>();
    private boolean selectionAnimationCoasting;
    private float selectionAnimationCoastTarget;

    private static final int ANIM_FRAME_MS = 16;
    private static final int ANIM_FRAME_MS_LARGE_BOARD = 33;
    private static final int LARGE_BOARD_CELL_THRESHOLD = 400;

    /** Previous-frame particle bounds, cleared on the next frame to avoid trails. */
    private Rectangle lastParticlePixelBounds;
    /** Union of particle footprints during shatter; used to refresh tiles once fall begins. */
    private Rectangle shatterParticleFootprint;

    /**
     * Creates an empty board panel with a black background and mouse listener attached.
     */
    public GameBoardPanel()
    {
        setBackground(Color.BLACK);
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                handleClick(e.getX(), e.getY());
            }
        });
        addComponentListener(new ComponentAdapter()
        {
            @Override
            public void componentResized(ComponentEvent e)
            {
                repaint();
            }
        });
    }

    /**
     * Binds the panel to a board and settings snapshot.
     *
     * @param board    board to display
     * @param settings active game settings
     */
    public void configure(Board board, GameSettings settings)
    {
        this.board = board;
        this.settings = settings;
        this.highlightedGroup = null;
        animator.stop();
        stopSelectionAnimationTimer(true);
        setBackground(settings.backgroundColor());
        revalidate();
        repaint();
    }

    /**
     * Returns whether a move animation is playing.
     *
     * @return {@code true} while remove/fall/slide animation is active
     */
    public boolean isAnimating()
    {
        return animator.isRunning();
    }

    /**
     * Plays the remove animation then invokes {@code onComplete}.
     *
     * @param group      group being removed
     * @param onComplete callback when animation finishes (or immediately if disabled)
     */
    public void animateRemove(Board.Group group, Runnable onComplete)
    {
        highlightedGroup = null;
        stopSelectionAnimationTimer(true);
        Runnable wrapped = () ->
        {
            stopAnimationRepaintTimer();
            lastParticlePixelBounds = null;
            shatterParticleFootprint = null;
            onComplete.run();
            repaint();
        };
        Layout layout = computeLayout();
        int cellSize = layout != null ? layout.cellSize : 32;
        if (animator.start(board, group, settings, cellSize, wrapped))
        {
            lastParticlePixelBounds = null;
            shatterParticleFootprint = null;
            startAnimationRepaintTimer();
        }
        else
        {
            wrapped.run();
        }
    }

    /**
     * Sets the highlighted tile group and updates gem spin state.
     *
     * @param group group to highlight, or {@code null} to clear
     */
    public void setHighlightedGroup(Board.Group group)
    {
        if (highlightedGroup != null && group != null && !groupsEqual(highlightedGroup, group))
        {
            beginSelectionAnimationCoastIfNeeded();
        }
        else if (highlightedGroup != null && group == null)
        {
            beginSelectionAnimationCoastIfNeeded();
        }
        this.highlightedGroup = group;
        updateSelectionAnimationTimer();
        repaint();
    }

    /**
     * Returns the currently highlighted group, if any.
     *
     * @return highlighted group, or {@code null}
     */
    public Board.Group highlightedGroup()
    {
        return highlightedGroup;
    }

    /**
     * Clears the current selection and stops any selection animation.
     */
    public void clearHighlight()
    {
        beginSelectionAnimationCoastIfNeeded();
        highlightedGroup = null;
        updateSelectionAnimationTimer();
        repaint();
    }

    /**
     * Notifies the panel that game settings changed (e.g. animations toggled).
     * Stops selection animation when disabled and refreshes cached layers.
     */
    public void settingsChanged()
    {
        if (settings != null && !settings.selectionAnimationEnabled())
        {
            stopSelectionAnimationTimer(true);
        }
        else
        {
            updateSelectionAnimationTimer();
        }
        repaint();
    }

    /**
     * Registers a callback when the user confirms a highlighted group.
     *
     * @param listener callback receiving the confirmed group
     */
    public void setOnGroupConfirmed(Consumer<Board.Group> listener)
    {
        this.onGroupConfirmed = listener;
    }

    /**
     * Registers a callback when the selection is cleared by clicking empty space.
     *
     * @param listener callback with no arguments
     */
    public void setOnSelectionCleared(Runnable listener)
    {
        this.onSelectionCleared = listener;
    }

    /**
     * Registers a callback when a new group is selected.
     *
     * @param listener callback with no arguments
     */
    public void setOnSelectionChanged(Runnable listener)
    {
        this.onSelectionChanged = listener;
    }

    private static final float SELECTION_SPIN_DEGREES_PER_SECOND_2D = 187.5f;
    private static final float SELECTION_SPIN_DEGREES_PER_SECOND_3D = 125f;

    /**
     * Stops the selection animation timer and optionally resets the animation angle.
     *
     * @param resetAngle whether to reset the animation angle
     */
    private void stopSelectionAnimationTimer(boolean resetAngle)
    {
        if (selectionAnimationTimer != null)
        {
            selectionAnimationTimer.stop();
            selectionAnimationTimer = null;
        }
        selectionAnimationCoasting = false;
        coastingGroups.clear();
        selectionAnimationCoastTarget = 0f;
        selectionAnimationLastNanos = 0L;
        if (resetAngle)
        {
            selectionAnimationAngle = 0f;
        }
    }

    /**
     * Returns whether a cell belongs to a group that is coasting to rest.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @return whether a cell belongs to a group that is coasting to rest
     */
    private boolean isInCoastingGroup(int x, int y)
    {
        for (Board.Group group : coastingGroups)
        {
            if (isInGroup(x, y, group))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Captures the current group so selection animation can finish one revolution after deselect.
     */
    private void beginSelectionAnimationCoastIfNeeded()
    {
        if (highlightedGroup == null || settings == null
                || !settings.selectionAnimationEnabled() || animator.isRunning())
        {
            return;
        }
        float normalized = selectionAnimationAngle % 360f;
        if (normalized < 0f)
        {
            normalized += 360f;
        }
        if (normalized < 0.5f)
        {
            selectionAnimationAngle = 0f;
            return;
        }
        coastingGroups.add(highlightedGroup);
        selectionAnimationCoasting = true;
        float nextTarget = (float) (Math.floor(selectionAnimationAngle / 360.0) + 1.0) * 360f;
        if (nextTarget > selectionAnimationCoastTarget)
        {
            selectionAnimationCoastTarget = nextTarget;
        }
    }

    /** Starts or stops the selection animation timer based on skin and settings. */
    private void updateSelectionAnimationTimer()
    {
        boolean shouldAnimateSelection = highlightedGroup != null
                && settings != null
                && settings.selectionAnimationEnabled()
                && !animator.isRunning();
        boolean shouldRun = shouldAnimateSelection || selectionAnimationCoasting;
        if (shouldRun && selectionAnimationTimer == null)
        {
            selectionAnimationLastNanos = System.nanoTime();
            selectionAnimationTimer = new Timer(16, e -> tickSelectionAnimation());
            selectionAnimationTimer.start();
        }
        else if (!shouldRun)
        {
            stopSelectionAnimationTimer(true);
        }
    }

    /**
     * Advances selection animation and ends coasting when the target is reached.
     */
    private void tickSelectionAnimation()
    {
        if (settings == null || !settings.selectionAnimationEnabled())
        {
            stopSelectionAnimationTimer(true);
            repaint();
            return;
        }

        long now = System.nanoTime();
        if (selectionAnimationLastNanos == 0L)
        {
            selectionAnimationLastNanos = now;
        }
        float deltaSec = (now - selectionAnimationLastNanos) / 1_000_000_000f;
        selectionAnimationLastNanos = now;
        deltaSec = Math.min(deltaSec, 0.1f);

        float degreesPerSecond = settings.enable3DAcceleration()
                && OpenGLGemCapability.isAvailable()
                ? SELECTION_SPIN_DEGREES_PER_SECOND_3D : SELECTION_SPIN_DEGREES_PER_SECOND_2D;
        selectionAnimationAngle += degreesPerSecond * deltaSec;
        if (selectionAnimationCoasting && selectionAnimationAngle >= selectionAnimationCoastTarget)
        {
            selectionAnimationAngle = 0f;
            selectionAnimationCoasting = false;
            coastingGroups.clear();
            selectionAnimationCoastTarget = 0f;
        }
        boolean selectionActive = highlightedGroup != null
                && settings.selectionAnimationEnabled()
                && !animator.isRunning();
        if (!selectionActive && !selectionAnimationCoasting)
        {
            if (selectionAnimationTimer != null)
            {
                selectionAnimationTimer.stop();
                selectionAnimationTimer = null;
            }
        }
        repaint();
    }

    /**
     * Starts the animation repaint timer.
     */
    private void startAnimationRepaintTimer()
    {
        stopAnimationRepaintTimer();
        int cells = board != null ? board.width() * board.height() : 0;
        int interval = cells > LARGE_BOARD_CELL_THRESHOLD ? ANIM_FRAME_MS_LARGE_BOARD : ANIM_FRAME_MS;
        animationRepaintTimer = new Timer(interval, e -> repaint());
        animationRepaintTimer.start();
    }

    /**
     * Stops the animation repaint timer.
     */
    private void stopAnimationRepaintTimer()
    {
        if (animationRepaintTimer != null)
        {
            animationRepaintTimer.stop();
            animationRepaintTimer = null;
        }
    }

    /**
     * Handles click-to-select and double-click-to-confirm input.
     *
     * @param px x coordinate
     * @param py y coordinate
     */
    private void handleClick(int px, int py)
    {
        if (animator.isRunning())
        {
            animator.skip();
            return;
        }
        if (board == null || settings == null)
        {
            return;
        }

        int[] cell = pixelToCell(px, py);
        if (cell == null)
        {
            clearSelectionIfNeeded();
            return;
        }

        Board.Group clicked = board.findGroupAt(cell[0], cell[1]);
        if (clicked == null)
        {
            clearSelectionIfNeeded();
            return;
        }

        // Confirm when clicking the same group again
        if (highlightedGroup != null && groupsEqual(highlightedGroup, clicked))
        {
            if (onGroupConfirmed != null)
            {
                onGroupConfirmed.accept(highlightedGroup);
            }
            beginSelectionAnimationCoastIfNeeded();
            highlightedGroup = null;
        }
        else
        {
            beginSelectionAnimationCoastIfNeeded();
            highlightedGroup = clicked;
            if (onSelectionChanged != null)
            {
                onSelectionChanged.run();
            }
        }
        updateSelectionAnimationTimer();
        repaint();
    }

    /**
     * Clears the selection if needed.
     */
    private void clearSelectionIfNeeded()
    {
        if (highlightedGroup != null)
        {
            beginSelectionAnimationCoastIfNeeded();
            highlightedGroup = null;
            if (onSelectionCleared != null)
            {
                onSelectionCleared.run();
            }
            updateSelectionAnimationTimer();
            repaint();
        }
    }

    /**
     * Returns whether two groups are equal.
     *
     * @param a group a
     * @param b group b
     * @return whether two groups are equal
     */
    private boolean groupsEqual(Board.Group a, Board.Group b)
    {
        if (a.color() != b.color() || a.size() != b.size())
        {
            return false;
        }
        return a.points().containsAll(b.points()) && b.points().containsAll(a.points());
    }

    /**
     * Maps panel pixel coordinates to board cell indices, or {@code null} if invalid.
     *
     * @param px x coordinate
     * @param py y coordinate
     * @return board cell indices
     */
    private int[] pixelToCell(int px, int py)
    {
        Layout layout = computeLayout();
        if (layout == null)
        {
            return null;
        }
        int x = (px - layout.offsetX) / layout.cellSize;
        int y = (py - layout.offsetY) / layout.cellSize;
        if (x < 0 || y < 0 || x >= board.width() || y >= board.height())
        {
            return null;
        }
        if (board.get(x, y) == Board.EMPTY)
        {
            return null;
        }
        return new int[]{x, y};
    }

    /**
     * Returns a preferred size that fits the current board layout.
     *
     * @return preferred panel dimensions
     */
    @Override
    public Dimension getPreferredSize()
    {
        if (board == null)
        {
            return new Dimension(400, 300);
        }
        Layout layout = computeLayoutForSize(
                getWidth() > 0 ? getWidth() : 640,
                getHeight() > 0 ? getHeight() : 480);
        return new Dimension(layout.totalWidth + 20, layout.totalHeight + 20);
    }

    /** Renders all visible cells, selection outline, and shatter particles. */
    @Override
    protected void paintComponent(Graphics g)
    {
        if (board == null || settings == null)
        {
            return;
        }

        if (!animator.isRunning())
        {
            super.paintComponent(g);
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Layout layout = computeLayout();
        if (layout == null)
        {
            g2.dispose();
            return;
        }

        Board drawBoard = animator.displayBoard(board);
        boolean highlightActive = highlightedGroup != null && !animator.isRunning();

        if (!animator.isRunning())
        {
            lastParticlePixelBounds = null;
            shatterParticleFootprint = null;
            drawBoardBackground(g2, layout);
            paintIdleBoard(g2, layout, drawBoard, highlightActive);
        }
        else
        {
            paintAnimatingBoard(g2, layout, drawBoard);
        }

        if (highlightActive)
        {
            TileRenderer.drawSelectionOutline(g2, highlightedGroup,
                    layout.offsetX, layout.offsetY, layout.cellSize, settings);
        }

        g2.dispose();
    }

    /**
     * Draws the board at rest: static cells render directly to the screen; highlighted
     * or coasting cells are drawn on top at full quality (same path as selection).
     */
    private void paintIdleBoard(Graphics2D g2, Layout layout, Board drawBoard, boolean highlightActive)
    {
        paintStaticIdleCells(g2, layout, drawBoard, highlightActive);
        if (hasIdleOverlayCells(highlightActive))
        {
            paintDynamicIdleCells(g2, layout, drawBoard, highlightActive);
        }
    }

    /**
     * Paints the board-area background beneath tiles (solid color today; image-ready).
     *
     * @param g2     target graphics context
     * @param layout current board layout
     */
    private void drawBoardBackground(Graphics2D g2, Layout layout)
    {
        g2.setColor(settings.backgroundColor());
        g2.fillRect(layout.offsetX, layout.offsetY, layout.totalWidth, layout.totalHeight);
    }

    /**
     * Draws a move animation by updating only regions that change each frame.
     */
    private void paintAnimatingBoard(Graphics2D g2, Layout layout, Board drawBoard)
    {
        clearBoardLetterboxMargins(g2, layout);

        if (usesFullBoardAnimRepaint())
        {
            paintFullBoardAnimFrame(g2, layout, drawBoard);
            return;
        }

        BoardMoveAnimator.AnimationPhase phase = animator.animationPhase();
        if (phase == BoardMoveAnimator.AnimationPhase.SHATTER)
        {
            Rectangle particleClear = particleClearRegion(layout);
            if (particleClear != null)
            {
                shatterParticleFootprint = unionPixelRect(shatterParticleFootprint, particleClear);
            }
            int[] bounds = shatterRepaintCellBounds(layout, drawBoard, particleClear);
            clearAnimDirtyRect(g2, layout, growPixelRect(unionPixelClear(bounds, layout, particleClear)));
            paintCellsInBounds(g2, layout, drawBoard, bounds);
            drawParticles(g2, layout);
        }
        else if (phase == BoardMoveAnimator.AnimationPhase.FALL)
        {
            lastParticlePixelBounds = null;
            int[] bounds = animator.fallDirtyCellBounds();
            bounds = unionCellBounds(bounds,
                    pixelRectToCellBounds(shatterParticleFootprint, layout, drawBoard.width(), drawBoard.height()));
            shatterParticleFootprint = null;
            clearAnimDirtyRect(g2, layout, growPixelRect(cellBoundsToPixelRect(bounds, layout)));
            paintCellsInBounds(g2, layout, drawBoard, bounds);
        }
        else if (phase == BoardMoveAnimator.AnimationPhase.SLIDE)
        {
            lastParticlePixelBounds = null;
            int[] bounds = animator.slideDirtyCellBounds();
            clearAnimDirtyRect(g2, layout, growPixelRect(cellBoundsToPixelRect(bounds, layout)));
            paintCellsInBounds(g2, layout, drawBoard, bounds);
        }
    }

    /** Classic is cheap to draw; full-board repaints avoid shared-border partial-update seams. */
    private boolean usesFullBoardAnimRepaint()
    {
        return settings.skin() == GameSettings.Skin.CLASSIC;
    }

    private void paintFullBoardAnimFrame(Graphics2D g2, Layout layout, Board drawBoard)
    {
        g2.setColor(settings.backgroundColor());
        g2.fillRect(layout.offsetX, layout.offsetY, layout.totalWidth, layout.totalHeight);
        int[] full = new int[]{0, 0, drawBoard.width() - 1, drawBoard.height() - 1};
        paintCellsInBounds(g2, layout, drawBoard, full);
        if (animator.animationPhase() == BoardMoveAnimator.AnimationPhase.SHATTER)
        {
            drawParticles(g2, layout);
        }
        else
        {
            lastParticlePixelBounds = null;
            shatterParticleFootprint = null;
        }
    }

    private static Rectangle unionPixelClear(int[] bounds, Layout layout, Rectangle extraClear)
    {
        return unionPixelRect(growPixelRect(cellBoundsToPixelRect(bounds, layout)), extraClear);
    }

    /**
     * Cell bounds to repaint during shatter: removed group, particle drift, and trail erase.
     */
    private int[] shatterRepaintCellBounds(Layout layout, Board drawBoard, Rectangle particleClear)
    {
        int[] shatter = animator.shatterDirtyCellBounds();
        int[] particles = pixelRectToCellBounds(particleClear, layout, drawBoard.width(), drawBoard.height());
        return unionCellBounds(shatter, particles);
    }

    /** Clears panel margins around the centered board grid (letterboxing). */
    private void clearBoardLetterboxMargins(Graphics2D g2, Layout layout)
    {
        g2.setColor(getBackground());
        int boardRight = layout.offsetX + layout.totalWidth;
        int boardBottom = layout.offsetY + layout.totalHeight;
        if (layout.offsetX > 0)
        {
            g2.fillRect(0, 0, layout.offsetX, getHeight());
        }
        if (boardRight < getWidth())
        {
            g2.fillRect(boardRight, 0, getWidth() - boardRight, getHeight());
        }
        if (layout.offsetY > 0)
        {
            g2.fillRect(layout.offsetX, 0, layout.totalWidth, layout.offsetY);
        }
        if (boardBottom < getHeight())
        {
            g2.fillRect(layout.offsetX, boardBottom, layout.totalWidth, getHeight() - boardBottom);
        }
    }

    private static Rectangle unionPixelRect(Rectangle a, Rectangle b)
    {
        return unionRect(a, b);
    }

    private static int[] unionCellBounds(int[] a, int[] b)
    {
        if (a.length < 4)
        {
            return b.length < 4 ? new int[0] : b.clone();
        }
        if (b.length < 4)
        {
            return a.clone();
        }
        return new int[]{
                Math.min(a[0], b[0]),
                Math.min(a[1], b[1]),
                Math.max(a[2], b[2]),
                Math.max(a[3], b[3])
        };
    }

    private static int[] pixelRectToCellBounds(Rectangle rect, Layout layout, int boardW, int boardH)
    {
        if (rect == null || boardW <= 0 || boardH <= 0)
        {
            return new int[0];
        }
        int minX = (int) Math.floor((rect.x - layout.offsetX) / (double) layout.cellSize);
        int minY = (int) Math.floor((rect.y - layout.offsetY) / (double) layout.cellSize);
        int maxX = (int) Math.floor((rect.x + rect.width - 1 - layout.offsetX) / (double) layout.cellSize);
        int maxY = (int) Math.floor((rect.y + rect.height - 1 - layout.offsetY) / (double) layout.cellSize);
        minX = Math.max(0, minX);
        minY = Math.max(0, minY);
        maxX = Math.min(boardW - 1, maxX);
        maxY = Math.min(boardH - 1, maxY);
        if (minX > maxX || minY > maxY)
        {
            return new int[0];
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    private static Rectangle growPixelRect(Rectangle rect)
    {
        if (rect == null)
        {
            return null;
        }
        Rectangle grown = new Rectangle(rect);
        grown.grow(1, 1);
        return grown;
    }

    /** Union of this frame's and last frame's particle bounds so trails are erased. */
    private Rectangle particleClearRegion(Layout layout)
    {
        Rectangle current = animator.particlePixelBounds(
                layout.offsetX, layout.offsetY, layout.cellSize);
        Rectangle clear = unionRect(current, lastParticlePixelBounds);
        lastParticlePixelBounds = current;
        if (clear != null)
        {
            clear.grow(layout.cellSize / 3, layout.cellSize / 3);
        }
        return clear;
    }

    private static Rectangle unionRect(Rectangle a, Rectangle b)
    {
        if (a == null)
        {
            return b == null ? null : new Rectangle(b);
        }
        if (b == null)
        {
            return new Rectangle(a);
        }
        int x0 = Math.min(a.x, b.x);
        int y0 = Math.min(a.y, b.y);
        int x1 = Math.max(a.x + a.width, b.x + b.width);
        int y1 = Math.max(a.y + a.height, b.y + b.height);
        return new Rectangle(x0, y0, x1 - x0, y1 - y0);
    }

    private static Rectangle cellBoundsToPixelRect(int[] bounds, Layout layout)
    {
        if (bounds.length < 4)
        {
            return null;
        }
        int px = layout.offsetX + bounds[0] * layout.cellSize;
        int py = layout.offsetY + bounds[1] * layout.cellSize;
        int pw = (bounds[2] - bounds[0] + 1) * layout.cellSize;
        int ph = (bounds[3] - bounds[1] + 1) * layout.cellSize;
        return new Rectangle(px, py, pw, ph);
    }

    /**
     * Clears a pixel rectangle using board background inside the grid and panel background outside it.
     */
    private void clearAnimDirtyRect(Graphics2D g2, Layout layout, Rectangle dirty)
    {
        if (dirty == null || dirty.isEmpty())
        {
            return;
        }
        int boardLeft = layout.offsetX;
        int boardRight = layout.offsetX + layout.totalWidth;
        int boardTop = layout.offsetY;
        int boardBottom = layout.offsetY + layout.totalHeight;

        int dirtyRight = dirty.x + dirty.width;
        int dirtyBottom = dirty.y + dirty.height;

        if (dirty.x < boardLeft)
        {
            g2.setColor(getBackground());
            int w = Math.min(boardLeft - dirty.x, dirty.width);
            g2.fillRect(dirty.x, dirty.y, w, dirty.height);
        }
        if (dirtyRight > boardRight)
        {
            g2.setColor(getBackground());
            int x = Math.max(boardRight, dirty.x);
            g2.fillRect(x, dirty.y, dirtyRight - x, dirty.height);
        }

        int ix0 = Math.max(dirty.x, boardLeft);
        int ix1 = Math.min(dirtyRight, boardRight);
        int iy0 = Math.max(dirty.y, boardTop);
        int iy1 = Math.min(dirtyBottom, boardBottom);
        if (ix1 > ix0 && iy1 > iy0)
        {
            g2.setColor(settings.backgroundColor());
            g2.fillRect(ix0, iy0, ix1 - ix0, iy1 - iy0);
        }
    }

    private void paintCellsInBounds(Graphics2D g2, Layout layout, Board drawBoard, int[] bounds)
    {
        if (bounds.length < 4)
        {
            return;
        }
        int minX = bounds[0];
        int minY = bounds[1];
        int maxX = bounds[2];
        int maxY = bounds[3];
        for (int y = minY; y <= maxY; y++)
        {
            for (int x = minX; x <= maxX; x++)
            {
                if (animator.isRemovedCell(x, y))
                {
                    continue;
                }
                int colorIndex = drawBoard.get(x, y);
                if (colorIndex == Board.EMPTY)
                {
                    continue;
                }
                if (animator.isDynamicCell(x, y, drawBoard))
                {
                    drawAnimatedCell(g2, layout, x, y, colorIndex);
                }
                else
                {
                    drawAnimRestCell(g2, layout, x, y, colorIndex);
                }
            }
        }
    }

    /** Draws a rest tile in a dirty animation region at full quality (same path as idle). */
    private void drawAnimRestCell(Graphics2D g2, Layout layout, int x, int y, int colorIndex)
    {
        int px = layout.offsetX + x * layout.cellSize;
        int py = layout.offsetY + y * layout.cellSize;
        TileRenderer.drawCell(g2, px, py, layout.cellSize, colorIndex, settings, false, 0f);
    }

    /**
     * Returns whether there are idle overlay cells.
     *
     * @param highlightActive whether a selection overlay is active
     * @return whether there are idle overlay cells
     */
    private boolean hasIdleOverlayCells(boolean highlightActive)
    {
        return highlightActive || selectionAnimationCoasting;
    }

    /**
     * Returns whether a cell is an idle overlay cell.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param highlightActive whether a selection overlay is active
     * @return whether a cell is an idle overlay cell
     */
    private boolean isIdleOverlayCell(int x, int y, boolean highlightActive)
    {
        if (highlightActive && isInGroup(x, y, highlightedGroup))
        {
            return true;
        }
        return selectionAnimationCoasting && isInCoastingGroup(x, y);
    }

    /**
     * Paints the static idle cells.
     *
     * @param g2 target graphics context
     * @param layout current board layout
     * @param drawBoard board to draw
     * @param highlightActive whether a selection overlay is active
     */
    private void paintStaticIdleCells(Graphics2D g2, Layout layout, Board drawBoard,
                                      boolean highlightActive)
    {
        for (int y = 0; y < drawBoard.height(); y++)
        {
            for (int x = 0; x < drawBoard.width(); x++)
            {
                if (isIdleOverlayCell(x, y, highlightActive))
                {
                    continue;
                }
                int colorIndex = drawBoard.get(x, y);
                if (colorIndex == Board.EMPTY)
                {
                    continue;
                }
                int px = layout.offsetX + x * layout.cellSize;
                int py = layout.offsetY + y * layout.cellSize;
                TileRenderer.drawCell(g2, px, py, layout.cellSize, colorIndex, settings, false, 0f);
            }
        }
    }

    /**
     * Draws highlighted and coasting selection-animation cells on top of the static idle layer.
     *
     * @param g2 target graphics context
     * @param layout current board layout
     * @param drawBoard board to draw
     * @param highlightActive whether a selection overlay is active
     */
    private void paintDynamicIdleCells(Graphics2D g2, Layout layout, Board drawBoard,
                                       boolean highlightActive)
    {
        boolean selectionAnim = settings.selectionAnimationEnabled();
        for (int y = 0; y < drawBoard.height(); y++)
        {
            for (int x = 0; x < drawBoard.width(); x++)
            {
                int colorIndex = drawBoard.get(x, y);
                if (colorIndex == Board.EMPTY)
                {
                    continue;
                }

                boolean highlighted = highlightActive && isInGroup(x, y, highlightedGroup);
                boolean coasting = selectionAnimationCoasting && isInCoastingGroup(x, y);
                if (!highlighted && !coasting)
                {
                    continue;
                }

                int px = layout.offsetX + x * layout.cellSize;
                int py = layout.offsetY + y * layout.cellSize;
                float spin = selectionAnim ? selectionAnimationAngle : 0f;

                if (highlighted)
                {
                    TileRenderer.drawCell(g2, px, py, layout.cellSize, colorIndex, settings,
                            true, spin);
                }
                else if (selectionAnim && selectionAnimationAngleNeedsFullDraw())
                {
                    TileRenderer.drawCell(g2, px, py, layout.cellSize, colorIndex, settings,
                            false, spin);
                }
            }
        }
    }

    /**
     * Returns whether the selection animation angle needs a full draw.
     *
     * @return whether the selection animation angle needs a full draw
     */
    private boolean selectionAnimationAngleNeedsFullDraw()
    {
        float angleNorm = selectionAnimationAngle % 360f;
        if (angleNorm < 0f)
        {
            angleNorm += 360f;
        }
        return angleNorm >= 0.5f && angleNorm <= 359.5f;
    }

    /**
     * Draws an animated cell.
     *
     * @param g2 target graphics context
     * @param layout current board layout
     * @param x x coordinate
     * @param y y coordinate
     * @param colorIndex color index
     */
    private void drawAnimatedCell(Graphics2D g2, Layout layout, int x, int y, int colorIndex)
    {
        float xOffCols = animator.xOffsetColumns(x);
        float yOffCells = animator.yOffsetCells(x, y);
        int px = layout.offsetX + Math.round((x + xOffCols) * layout.cellSize);
        int py = layout.offsetY + Math.round((y + yOffCells) * layout.cellSize);
        TileRenderer.drawCell(g2, px, py, layout.cellSize, colorIndex, settings, false, 0f);
    }

    /**
     * Draws shatter particles from the remove animation.
     *
     * @param g2 target graphics context
     * @param layout current board layout
     */
    private void drawParticles(Graphics2D g2, Layout layout)
    {
        for (BoardMoveAnimator.Particle particle : animator.particles())
        {
            int px = layout.offsetX + Math.round(particle.cellX() * layout.cellSize);
            int py = layout.offsetY + Math.round(particle.cellY() * layout.cellSize);
            int size = particle.size();
            Color c = particle.color();
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(),
                    (int) (255 * particle.alpha())));
            AffineTransform old = g2.getTransform();
            g2.rotate(Math.toRadians(particle.rotation()), px, py);
            g2.fillRect(px - size / 2, py - size / 2, size, size);
            g2.setTransform(old);
        }
    }

    /**
     * Returns whether a cell is in a group.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param group group
     * @return whether a cell is in a group
     */
    private boolean isInGroup(int x, int y, Board.Group group)
    {
        if (group == null)
        {
            return false;
        }
        for (Board.Point p : group.points())
        {
            if (p.x() == x && p.y() == y)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Computes the layout for the current panel size.
     *
     * @return layout
     */
    private Layout computeLayout()
    {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0)
        {
            w = 640;
            h = 480;
        }
        return computeLayoutForSize(w, h);
    }

    /**
     * Computes cell size and centering offsets for the current panel size.
     *
     * @param panelW panel width
     * @param panelH panel height
     * @return layout
     */
    private Layout computeLayoutForSize(int panelW, int panelH)
    {
        if (board == null)
        {
            return null;
        }
        int padding = 10;
        int availW = panelW - padding * 2;
        int availH = panelH - padding * 2;
        int cellSize = Math.max(8, Math.min(availW / board.width(), availH / board.height()));
        int totalWidth = cellSize * board.width();
        int totalHeight = cellSize * board.height();
        int offsetX = (panelW - totalWidth) / 2;
        int offsetY = (panelH - totalHeight) / 2;
        return new Layout(cellSize, offsetX, offsetY, totalWidth, totalHeight);
    }

    private record Layout(int cellSize, int offsetX, int offsetY, int totalWidth, int totalHeight)
    {
    }
}
