package com.failprooftech.ui.animation;

import com.failprooftech.model.Board;
import com.failprooftech.model.GameSettings;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Drives shatter, fall, and column-slide animations for a board move.
 */
public final class BoardMoveAnimator
{

    private static final int FRAME_MS = 16;
    private static final int SHATTER_MS = 380;
    /** Upper bound so shatter waits for particles to finish but cannot stall the game. */
    private static final int SHATTER_MAX_MS = SHATTER_MS + 28 * FRAME_MS + 32;
    private static final int FALL_MS = 420;
    private static final int SLIDE_MS = 280;

    private final List<Particle> particles = new ArrayList<>();
    private final Map<Long, Float> yOffsetsCells = new HashMap<>();
    private final Map<Integer, Integer> newColumnFromOld = new HashMap<>();
    private float slideProgress = 1f;
    private float fallProgress = 1f;

    private javax.swing.Timer timer;
    private long phaseStart;
    private Phase phase = Phase.DONE;
    private Runnable onComplete;

    private Board boardBefore;
    private Board boardAfterGravity;
    private Board boardFinal;
    private Board.Group removedGroup;

    /**
     * Active animation phase exposed for rendering optimizations.
     */
    public enum AnimationPhase
    {
        SHATTER,
        FALL,
        SLIDE
    }

    /**
     * Active animation phase.
     */
    private enum Phase
    {
        SHATTER,
        FALL,
        SLIDE,
        DONE
    }

    /**
     * Starts the remove animation unless animations are disabled.
     *
     * @param before     board before the move
     * @param group      group being removed
     * @param settings   game settings
     * @param cellSize   tile edge length in pixels on screen
     * @param onComplete callback when animation finishes
     * @return {@code true} if animation started; {@code false} if disabled
     */
    public boolean start(Board before, Board.Group group, GameSettings settings, int cellSize,
                         Runnable onComplete)
    {
        stop();
        this.onComplete = onComplete;
        this.removedGroup = group;
        this.boardBefore = before.copy();

        if (!settings.animationsEnabled())
        {
            return false;
        }

        boardAfterGravity = computeAfterGravity(before, group);
        boardFinal = computeFinalBoard(before, group);
        prepareFallOffsets();
        prepareSlideMap();

        spawnParticles(group, settings, cellSize, before.width() * before.height());

        phase = Phase.SHATTER;
        fallProgress = 0f;
        slideProgress = 0f;
        phaseStart = System.currentTimeMillis();
        timer = new javax.swing.Timer(FRAME_MS, e -> tick());
        timer.start();
        return true;
    }

    /**
     * Returns whether an animation is currently running.
     *
     * @return {@code true} while shatter, fall, or slide is active
     */
    public boolean isRunning()
    {
        return phase != Phase.DONE;
    }

    /**
     * Returns the current animation phase, or {@code null} when idle.
     *
     * @return active phase, or {@code null}
     */
    public AnimationPhase animationPhase()
    {
        return switch (phase)
        {
            case SHATTER -> AnimationPhase.SHATTER;
            case FALL -> AnimationPhase.FALL;
            case SLIDE -> AnimationPhase.SLIDE;
            default -> null;
        };
    }

    /**
     * Returns whether a cell moves during the current animation phase.
     *
     * @param x            column index
     * @param y            row index
     * @param displayBoard board snapshot for the active phase
     * @return {@code true} when the cell must be redrawn each frame
     */
    public boolean isDynamicCell(int x, int y, Board displayBoard)
    {
        if (phase == Phase.FALL)
        {
            return yOffsetsCells.containsKey(pack(x, y));
        }
        if (phase == Phase.SLIDE)
        {
            return newColumnFromOld.containsKey(x) && displayBoard.get(x, y) != Board.EMPTY;
        }
        return false;
    }

    /**
     * Skips to the end of the animation.
     */
    public void skip()
    {
        if (isRunning())
        {
            finishImmediately();
        }
    }

    /**
     * Stops any running animation timer.
     */
    public void stop()
    {
        if (timer != null)
        {
            timer.stop();
            timer = null;
        }
        phase = Phase.DONE;
        particles.clear();
        yOffsetsCells.clear();
        newColumnFromOld.clear();
        clearAnimationBoards();
    }

    /**
     * Returns the board state to render for the current animation phase.
     *
     * @param fallback board to use when animation is idle
     * @return board snapshot for the active phase
     */
    public Board displayBoard(Board fallback)
    {
        return switch (phase)
        {
            case SHATTER -> boardBefore;
            case FALL -> boardAfterGravity;
            case SLIDE -> boardFinal;
            default -> fallback;
        };
    }

    /**
     * Returns vertical offset in cell units for fall animation.
     *
     * @param x column index
     * @param y row index
     * @return upward offset in cell units (positive means still falling)
     */
    public float yOffsetCells(int x, int y)
    {
        if (phase != Phase.FALL)
        {
            return 0f;
        }
        float start = yOffsetsCells.getOrDefault(pack(x, y), 0f);
        return start * (1f - fallProgress);
    }

    /**
     * Returns horizontal offset in column units for slide animation.
     *
     * @param column column index in the final board
     * @return horizontal offset in column units
     */
    public float xOffsetColumns(int column)
    {
        if (phase != Phase.SLIDE || !newColumnFromOld.containsKey(column))
        {
            return 0f;
        }
        int oldX = newColumnFromOld.get(column);
        return (oldX - column) * (1f - slideProgress);
    }

    /**
     * Returns active shatter particles.
     *
     * @return live particle list (do not modify)
     */
    public List<Particle> particles()
    {
        return particles;
    }

    /**
     * Returns cell bounds {@code [minX, minY, maxX, maxY]} that must be repainted during
     * shatter (removed group plus margin for particle drift). Empty when idle.
     */
    public int[] shatterDirtyCellBounds()
    {
        if (phase != Phase.SHATTER || removedGroup == null || removedGroup.points().isEmpty()
                || boardBefore == null)
        {
            return new int[0];
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Board.Point p : removedGroup.points())
        {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
        }
        int margin = 2;
        minX = Math.max(0, minX - margin);
        minY = Math.max(0, minY - margin);
        maxX = Math.min(boardBefore.width() - 1, maxX + margin);
        maxY = Math.min(boardBefore.height() - 1, maxY + margin);
        return new int[]{minX, minY, maxX, maxY};
    }

    /** Returns column indices with falling tiles during the fall phase. */
    public java.util.Set<Integer> fallColumns()
    {
        java.util.Set<Integer> columns = new java.util.HashSet<>();
        for (long packed : yOffsetsCells.keySet())
        {
            columns.add((int) (packed >> 32));
        }
        return columns;
    }

    /** Returns column indices that move or open during the slide phase (includes gaps). */
    public java.util.Set<Integer> slideColumns()
    {
        java.util.Set<Integer> columns = new java.util.HashSet<>();
        if (boardFinal == null)
        {
            return columns;
        }
        int maxCol = 0;
        for (Map.Entry<Integer, Integer> entry : newColumnFromOld.entrySet())
        {
            int dest = entry.getKey();
            int src = entry.getValue();
            int lo = Math.min(dest, src);
            int hi = Math.max(dest, src);
            for (int x = lo; x <= hi; x++)
            {
                columns.add(x);
            }
            maxCol = Math.max(maxCol, hi);
        }
        for (int x = maxCol + 1; x < boardFinal.width(); x++)
        {
            columns.add(x);
        }
        return columns;
    }

    /**
     * Returns cell bounds {@code [minX, minY, maxX, maxY]} covering each falling tile's
     * start and end rows (plus padding).
     */
    public int[] fallDirtyCellBounds()
    {
        if (phase != Phase.FALL || yOffsetsCells.isEmpty() || boardAfterGravity == null)
        {
            return new int[0];
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Map.Entry<Long, Float> entry : yOffsetsCells.entrySet())
        {
            long packed = entry.getKey();
            int x = (int) (packed >> 32);
            int newY = (int) (packed & 0xffffffffL);
            int startY = newY + (int) Math.ceil(entry.getValue());
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, Math.min(newY, startY));
            maxY = Math.max(maxY, Math.max(newY, startY));
        }
        int pad = 1;
        minX = Math.max(0, minX - pad);
        minY = Math.max(0, minY - pad);
        maxX = Math.min(boardAfterGravity.width() - 1, maxX + pad);
        maxY = Math.min(boardAfterGravity.height() - 1, maxY + pad);
        return new int[]{minX, minY, maxX, maxY};
    }

    /**
     * Returns cell bounds {@code [minX, minY, maxX, maxY]} for all sliding columns.
     */
    public int[] slideDirtyCellBounds()
    {
        java.util.Set<Integer> columns = slideColumns();
        if (columns.isEmpty() || boardFinal == null)
        {
            return new int[0];
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        for (int x : columns)
        {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
        }
        return new int[]{minX, 0, maxX, boardFinal.height() - 1};
    }

    /**
     * Returns a pixel rectangle enclosing all live particles, or {@code null} when empty.
     */
    public Rectangle particlePixelBounds(int offsetX, int offsetY, int cellSize)
    {
        if (particles.isEmpty())
        {
            return null;
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Particle particle : particles)
        {
            int px = offsetX + Math.round(particle.cellX() * cellSize);
            int py = offsetY + Math.round(particle.cellY() * cellSize);
            int half = particle.size() / 2 + 3;
            minX = Math.min(minX, px - half);
            minY = Math.min(minY, py - half);
            maxX = Math.max(maxX, px + half);
            maxY = Math.max(maxY, py + half);
        }
        return new Rectangle(minX, minY, maxX - minX, maxY - minY);
    }

    /**
     * Returns whether a cell should be hidden during shatter.
     *
     * @param x column index
     * @param y row index
     * @return {@code true} while the removed group is shattering at this cell
     */
    public boolean isRemovedCell(int x, int y)
    {
        if (phase != Phase.SHATTER || removedGroup == null)
        {
            return false;
        }
        for (Board.Point p : removedGroup.points())
        {
            if (p.x() == x && p.y() == y)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the group removed in the current animation, if any.
     *
     * @return removed group, or {@code null} when idle
     */
    public Board.Group removedGroup()
    {
        return removedGroup;
    }

    /**
     * Advances animation phases and particle simulation.
     */
    private void tick()
    {
        if (phase == Phase.SHATTER)
        {
            updateParticles();
        }
        long elapsed = System.currentTimeMillis() - phaseStart;

        if (phase == Phase.SHATTER && elapsed >= SHATTER_MS)
        {
            if (particles.isEmpty() || elapsed >= SHATTER_MAX_MS)
            {
                particles.clear();
                phase = Phase.FALL;
                phaseStart = System.currentTimeMillis();
            }
        }
        else if (phase == Phase.FALL)
        {
            fallProgress = Math.min(1f, (float) elapsed / FALL_MS);
            fallProgress = bounceOut(fallProgress);
            if (elapsed >= FALL_MS)
            {
                phase = Phase.SLIDE;
                phaseStart = System.currentTimeMillis();
                fallProgress = 1f;
            }
        }
        else if (phase == Phase.SLIDE)
        {
            slideProgress = Math.min(1f, (float) elapsed / SLIDE_MS);
            slideProgress = easeOutCubic(slideProgress);
            if (elapsed >= SLIDE_MS)
            {
                finishImmediately();
            }
        }
    }

    /**
     * Finishes the animation immediately.
     */
    private void finishImmediately()
    {
        if (timer != null)
        {
            timer.stop();
            timer = null;
        }
        phase = Phase.DONE;
        particles.clear();
        yOffsetsCells.clear();
        newColumnFromOld.clear();
        clearAnimationBoards();
        Runnable complete = onComplete;
        onComplete = null;
        if (complete != null)
        {
            complete.run();
        }
    }

    /** 
     * Releases board snapshots retained only for animation rendering. 
     */
    private void clearAnimationBoards()
    {
        boardBefore = null;
        boardAfterGravity = null;
        boardFinal = null;
        removedGroup = null;
    }

    /**
     * Computes the board state after gravity has been applied.
     *
     * @param before board before the move
     * @param group group being removed
     * @return board after gravity
     */
    private static Board computeAfterGravity(Board before, Board.Group group)
    {
        Board board = before.copy();
        for (Board.Point p : group.points())
        {
            board.set(p.x(), p.y(), Board.EMPTY);
        }
        board.applyGravity();
        return board;
    }

    /**
     * Computes the final board state after the group has been removed.
     *
     * @param before board before the move
     * @param group group being removed
     * @return final board
     */
    private static Board computeFinalBoard(Board before, Board.Group group)
    {
        Board board = before.copy();
        board.removeGroup(group);
        return board;
    }

    /**
     * Maps each falling tile to its starting vertical offset in cell units.
     */
    private void prepareFallOffsets()
    {
        Board afterRemove = beforeWithoutGroup();
        for (int x = 0; x < boardBefore.width(); x++)
        {
            List<Integer> oldYs = columnFilledYs(afterRemove, x);
            List<Integer> newYs = columnFilledYs(boardAfterGravity, x);
            for (int i = 0; i < newYs.size() && i < oldYs.size(); i++)
            {
                int oldY = oldYs.get(i);
                int newY = newYs.get(i);
                if (oldY != newY)
                {
                    yOffsetsCells.put(pack(x, newY), (float) (oldY - newY));
                }
            }
        }
    }

    /**
     * Returns the board state before the group has been removed.
     *
     * @return board before the group has been removed
     */
    private Board beforeWithoutGroup()
    {
        Board board = boardBefore.copy();
        for (Board.Point p : removedGroup.points())
        {
            board.set(p.x(), p.y(), Board.EMPTY);
        }
        return board;
    }

    /**
     * Maps final column indices to their pre-slide source columns.
     */
    private void prepareSlideMap()
    {
        int writeX = 0;
        for (int x = 0; x < boardAfterGravity.width(); x++)
        {
            if (!isColumnEmpty(boardAfterGravity, x))
            {
                if (x != writeX)
                {
                    newColumnFromOld.put(writeX, x);
                }
                writeX++;
            }
        }
    }

    /**
     * Spawns particles scaled to board size and tile dimensions.
     */
    private void spawnParticles(Board.Group group, GameSettings settings, int cellSize, int boardCells)
    {
        int perTile = particlesPerTile(cellSize, boardCells);
        int particlePx = particlePixelSize(cellSize);
        Random random = new Random();
        for (Board.Point p : group.points())
        {
            Color color = settings.colorAt(group.color());
            for (int i = 0; i < perTile; i++)
            {
                particles.add(new Particle(
                        p.x() + 0.5f,
                        p.y() + 0.5f,
                        (random.nextFloat() - 0.5f) * 0.18f,
                        random.nextFloat() * 0.08f + 0.04f,
                        random.nextFloat() * 360f,
                        particlePx,
                        color));
            }
        }
    }

    /** Fewer particles on large boards; slightly more on large tiles. */
    private static int particlesPerTile(int cellSize, int boardCells)
    {
        int count = Math.max(2, 6 - boardCells / 400);
        if (cellSize >= 48)
        {
            count = Math.min(8, count + 2);
        }
        else if (cellSize >= 36)
        {
            count = Math.min(7, count + 1);
        }
        else if (cellSize < 20)
        {
            count = Math.max(2, count - 1);
        }
        return count;
    }

    private static int particlePixelSize(int cellSize)
    {
        return Math.max(3, Math.min(12, Math.round(cellSize * 0.15f) + 2));
    }

    /**
     * Updates the particles.
     */
    private void updateParticles()
    {
        particles.removeIf(p ->
        {
            p.tick();
            return p.dead();
        });
    }

    /**
     * Returns the filled Y indices for a column.
     *
     * @param board board
     * @param x column index
     * @return filled Y indices
     */
    private static List<Integer> columnFilledYs(Board board, int x)
    {
        List<Integer> ys = new ArrayList<>();
        for (int y = board.height() - 1; y >= 0; y--)
        {
            if (board.get(x, y) != Board.EMPTY)
            {
                ys.add(y);
            }
        }
        return ys;
    }

    /**
     * Returns whether a column is empty.
     *
     * @param board board
     * @param x column index
     * @return {@code true} if the column is empty
     */
    private static boolean isColumnEmpty(Board board, int x)
    {
        for (int y = 0; y < board.height(); y++)
        {
            if (board.get(x, y) != Board.EMPTY)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Packs two integers into a single long.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @return packed long
     */
    private static long pack(int x, int y)
    {
        return ((long) x << 32) | (y & 0xffffffffL);
    }

    /**
     * Eases out a value using a cubic function.
     *
     * @param t value to ease out
     * @return eased value
     */
    private static float easeOutCubic(float t)
    {
        return 1f - (float) Math.pow(1 - t, 3);
    }

    /**
     * Bounces out a value using a cubic function.
     *
     * @param t value to bounce out
     * @return bounced value
     */
    private static float bounceOut(float t)
    {
        if (t < 1f / 2.75f)
        {
            return 7.5625f * t * t;
        }
        if (t < 2f / 2.75f)
        {
            t -= 1.5f / 2.75f;
            return 7.5625f * t * t + 0.75f;
        }
        if (t < 2.5f / 2.75f)
        {
            t -= 2.25f / 2.75f;
            return 7.5625f * t * t + 0.9375f;
        }
        t -= 2.625f / 2.75f;
        return 7.5625f * t * t + 0.984375f;
    }

    /**
     * A single shatter particle. Used to simulate the shatter animation.
     */
    public static final class Particle
    {
        private float cellX;
        private float cellY;
        private float velocityX;
        private float velocityY;
        private float rotation;
        private float rotationSpeed;
        private int size;
        private Color color;
        private int life;
        private static final int MAX_LIFE = 28;

        /**
         * Creates a new particle.
         *
         * @param cellX horizontal cell coordinate
         * @param cellY vertical cell coordinate
         * @param velocityX horizontal velocity
         * @param velocityY vertical velocity
         * @param rotationSpeed rotation speed in degrees per frame
         * @param size particle size in pixels
         * @param color particle color
         */
        Particle(float cellX, float cellY, float velocityX, float velocityY,
                 float rotationSpeed, int size, Color color)
        {
            this.cellX = cellX;
            this.cellY = cellY;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
            this.rotationSpeed = rotationSpeed;
            this.size = size;
            this.color = color;
            this.life = MAX_LIFE;
        }

        /**
         * Updates the particle.
         */
        void tick()
        {
            cellX += velocityX;
            cellY += velocityY;
            velocityY += 0.012f;
            rotation += rotationSpeed;
            life--;
        }

        /**
         * Returns whether the particle is dead.
         *
         * @return {@code true} if the particle is dead
         */
        boolean dead()
        {
            return life <= 0;
        }

        /**
         * Returns the horizontal cell coordinate.
         *
         * @return horizontal cell coordinate
         */
        public float cellX()
        {
            return cellX;
        }

        /**
         * Returns the vertical cell coordinate.
         *
         * @return vertical cell coordinate
         */
        public float cellY()
        {
            return cellY;
        }

        /**
         * Returns the rotation angle in degrees.
         *
         * @return rotation angle in degrees
         */
        public float rotation()
        {
            return rotation;
        }

        /**
         * Returns the particle size in pixels.
         *
         * @return particle size in pixels
         */
        public int size()
        {
            return size;
        }

        /**
         * Returns the particle color.
         *
         * @return particle color
         */
        public Color color()
        {
            return color;
        }

        /**
         * Returns the fade alpha in {@code 0..1} based on remaining life.
         *
         * @return fade alpha in {@code 0..1} based on remaining life
         */
        public float alpha()
        {
            return Math.max(0f, life / (float) MAX_LIFE);
        }
    }
}
