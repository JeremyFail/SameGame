package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * Semi-opaque overlay panel with animated loading text and indeterminate progress bar.
 */
public final class LoadingOverlay extends JPanel
{

    private static final int DOT_CYCLE_MS = 400;

    private final JLabel loadingLabel = new JLabel();
    private final JProgressBar progressBar = new JProgressBar();
    private final Timer dotTimer;
    private int dotCount;

    /**
     * Creates a loading overlay with centered content and a dark semi-transparent background.
     */
    public LoadingOverlay()
    {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        loadingLabel.setAlignmentX(CENTER_ALIGNMENT);
        loadingLabel.setForeground(Color.WHITE);

        progressBar.setIndeterminate(true);
        progressBar.setAlignmentX(CENTER_ALIGNMENT);
        progressBar.setMaximumSize(progressBar.getPreferredSize());

        add(Box.createVerticalGlue());
        add(loadingLabel);
        add(Box.createRigidArea(new java.awt.Dimension(0, 12)));
        add(progressBar);
        add(Box.createVerticalGlue());

        dotTimer = new Timer(DOT_CYCLE_MS, e -> advanceLoadingDots());
        dotTimer.setInitialDelay(DOT_CYCLE_MS);
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, 160));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }

    /**
     * Shows the overlay and starts the loading dot animation.
     */
    public void showOverlay()
    {
        dotCount = 0;
        loadingLabel.setText(Messages.get("loading.base"));
        setVisible(true);
        dotTimer.start();
    }

    /**
     * Hides the overlay and stops the loading dot animation.
     */
    public void hideOverlay()
    {
        dotTimer.stop();
        setVisible(false);
    }

    /**
     * Cycles the animated dots appended to the loading message.
     */
    private void advanceLoadingDots()
    {
        dotCount = (dotCount + 1) % 4;
        loadingLabel.setText(Messages.get("loading.base") + ".".repeat(dotCount));
    }
}
