package com.failprooftech.model;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Manages the state of an active SameGame session including score, moves, undo, and redo.
 */
public final class GameSession
{

    private GameSettings settings;
    private Board board;
    private Board initialBoard;
    private long seed;
    private int score;
    private int moveCount;
    private boolean locked;
    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();

    /**
     * Creates a new session with the given settings.
     *
     * @param settings the game configuration
     */
    public GameSession(GameSettings settings)
    {
        this.settings = settings;
    }

    /**
     * Starts a new game by generating a board from the given seed.
     *
     * @param seed the random seed for board generation
     */
    public void newGame(long seed)
    {
        var generated = BoardGenerator.generate(settings, seed);
        newGame(generated.board(), generated.seed());
    }

    /**
     * Starts a new game with a pre-built board and seed.
     *
     * @param board the board to play
     * @param seed  the seed associated with this board
     */
    public void newGame(Board board, long seed)
    {
        this.board = board;
        this.initialBoard = board.copy();
        this.seed = seed;
        this.score = 0;
        this.moveCount = 0;
        this.locked = false;
        undoStack.clear();
        redoStack.clear();
    }

    /**
     * Starts a new game using a pseudo-random seed.
     */
    public void newRandomGame()
    {
        newGame(System.nanoTime());
    }

    /**
     * Restores the board to its initial state at the start of the current game.
     */
    public void restart()
    {
        this.board = initialBoard.copy();
        this.score = 0;
        this.moveCount = 0;
        this.locked = false;
        undoStack.clear();
        redoStack.clear();
    }

    /**
     * Applies a move by removing the given group and updating the score.
     *
     * @param group the group to remove
     * @return {@code true} if the move was valid and applied
     */
    public boolean applyMove(Board.Group group)
    {
        if (locked || group == null || group.size() < 2)
        {
            return false;
        }
        undoStack.push(snapshotOfCurrentState());
        redoStack.clear();
        board.removeGroup(group);
        score += Scoring.pointsForGroup(group.size());
        moveCount++;
        return true;
    }

    /**
     * Reverts the most recent move.
     *
     * @return {@code true} if a move was undone
     */
    public boolean undo()
    {
        if (locked || undoStack.isEmpty())
        {
            return false;
        }
        redoStack.push(snapshotOfCurrentState());
        Snapshot snapshot = undoStack.pop();
        restoreSnapshot(snapshot);
        return true;
    }

    /**
     * Re-applies the most recently undone move.
     *
     * @return {@code true} if a move was redone
     */
    public boolean redo()
    {
        if (locked || redoStack.isEmpty())
        {
            return false;
        }
        undoStack.push(snapshotOfCurrentState());
        Snapshot snapshot = redoStack.pop();
        restoreSnapshot(snapshot);
        return true;
    }

    /**
     * Returns whether at least one move can be undone.
     *
     * @return {@code true} if undo is available
     */
    public boolean canUndo()
    {
        return !locked && !undoStack.isEmpty();
    }

    /**
     * Returns whether at least one move can be redone.
     *
     * @return {@code true} if redo is available
     */
    public boolean canRedo()
    {
        return !locked && !redoStack.isEmpty();
    }

    /**
     * Locks the session so no further moves can be made.
     */
    public void lock()
    {
        locked = true;
    }

    /**
     * Unlocks the session for normal play.
     */
    public void unlock()
    {
        locked = false;
    }

    /**
     * Returns whether the session is locked after game over.
     *
     * @return {@code true} if moves are blocked
     */
    public boolean isLocked()
    {
        return locked;
    }

    /**
     * Returns whether no valid moves remain on the board.
     *
     * @return {@code true} if the game is over
     */
    public boolean isGameOver()
    {
        return !board.hasAnyMove();
    }

    /**
     * Returns whether the player has scored at least one point.
     *
     * @return {@code true} if score is greater than zero
     */
    public boolean hasScore()
    {
        return score > 0;
    }

    /**
     * Returns whether the player has made at least one move.
     *
     * @return {@code true} if play has started
     */
    public boolean hasStarted()
    {
        return moveCount > 0;
    }

    /**
     * Returns the current game settings.
     *
     * @return the settings
     */
    public GameSettings settings()
    {
        return settings;
    }

    /**
     * Replaces the session settings without resetting the current game.
     *
     * @param newSettings the updated settings
     */
    public void applySettings(GameSettings newSettings)
    {
        this.settings = newSettings;
    }

    /**
     * Returns the current board state.
     *
     * @return the active board
     */
    public Board board()
    {
        return board;
    }

    /**
     * Returns the seed for the current game.
     *
     * @return the game seed
     */
    public long seed()
    {
        return seed;
    }

    /**
     * Returns the current score.
     *
     * @return the score
     */
    public int score()
    {
        return score;
    }

    /**
     * Returns the number of moves played in the current game.
     *
     * @return the move count
     */
    public int moveCount()
    {
        return moveCount;
    }

    /**
     * Captures the current board and score as a compact snapshot.
     *
     * @return a snapshot of the current session state
     */
    private Snapshot snapshotOfCurrentState()
    {
        return new Snapshot(
                board.cellsCopy(),
                board.width(),
                board.height(),
                board.numColors(),
                score,
                moveCount);
    }

    /**
     * Restores session state from a snapshot.
     *
     * @param snapshot the snapshot to restore
     */
    private void restoreSnapshot(Snapshot snapshot)
    {
        board = new Board(snapshot.width(), snapshot.height(), snapshot.numColors(), snapshot.cells());
        score = snapshot.score();
        moveCount = snapshot.moveCount();
    }

    /**
     * Compact board snapshot storing cell data as a primitive array.
     *
     * @param cells     flat cell values in row-major order
     * @param width     board width at capture time
     * @param height    board height at capture time
     * @param numColors color count at capture time
     * @param score     score at capture time
     * @param moveCount move count at capture time
     */
    private record Snapshot(int[] cells, int width, int height, int numColors, int score, int moveCount)
    {
    }
}
