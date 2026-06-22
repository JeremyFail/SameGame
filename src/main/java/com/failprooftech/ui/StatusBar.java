package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

/**
 * Status bar with three columns: Count/Points (left), Time (center), Score (right).
 */
public final class StatusBar extends JPanel
{

    private static final int LABEL_GAP = 28;

    private final JLabel countLabel = new JLabel();
    private final JLabel pointLabel = new JLabel();
    private final JLabel timerLabel = new JLabel("");
    private final JLabel scoreLabel = new JLabel();

    /**
     * Creates a three-column status bar.
     */
    public StatusBar()
    {
        super(new GridLayout(1, 3));
        setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        Font font = new Font(Font.MONOSPACED, Font.BOLD, 12);
        countLabel.setFont(font);
        pointLabel.setFont(font);
        timerLabel.setFont(font);
        scoreLabel.setFont(font);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, LABEL_GAP, 0));
        left.add(countLabel);
        left.add(pointLabel);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        center.add(timerLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(scoreLabel);

        add(left);
        add(center);
        add(right);
        applyLocale();
    }

    /**
     * Reloads localized label prefixes.
     */
    public void applyLocale()
    {
        setSelection(0, 0);
        setScore(0);
    }

    /**
     * Updates the selection count and points labels.
     *
     * @param count  number of selected tiles
     * @param points points for the current selection
     */
    public void setSelection(int count, int points)
    {
        countLabel.setText(Messages.format("status.count", count));
        pointLabel.setText(Messages.format("status.points", points));
    }

    /**
     * Clears the selection display.
     */
    public void clearSelection()
    {
        setSelection(0, 0);
    }

    /**
     * Updates the score label.
     *
     * @param score current game score
     */
    public void setScore(int score)
    {
        scoreLabel.setText(Messages.format("status.score", score));
    }

    /**
     * Sets timer display text in the center column.
     *
     * @param text timer text, or {@code null} to clear
     */
    public void setTimerText(String text)
    {
        timerLabel.setText(text == null ? "" : text);
    }

    /**
     * No-op kept for API compatibility; timer label is always present in center column.
     */
    public void enableTimerDisplay()
    {
    }
}
