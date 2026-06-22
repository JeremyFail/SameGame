package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;
import com.failprooftech.model.Board;
import com.failprooftech.model.GameSettings;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * Pinned frame displaying remaining block counts by color.
 */
public final class ObjectivesFrame extends PinnedFrame
{

    private final JLabel headerLabel = new JLabel();
    private final JPanel colorsPanel = new JPanel(new GridLayout(0, 1, 4, 4));
    private Board board;
    private GameSettings settings;

    /**
     * Creates an objectives frame pinned to the given owner.
     *
     * @param owner owning frame
     */
    public ObjectivesFrame(JFrame owner)
    {
        super(owner, Messages.get("objectives.title"));
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(headerLabel, BorderLayout.NORTH);
        content.add(colorsPanel, BorderLayout.CENTER);
        setContentPane(content);
        setPreferredSize(new Dimension(220, 280));
        pack();
        UiScale.applyMinimumSize(this, owner, 240, 300);
        applyLocale();
    }

    /**
     * Reloads localized frame text.
     */
    public void applyLocale()
    {
        setTitle(Messages.get("objectives.title"));
        headerLabel.setText(Messages.get("objectives.header"));
        if (board != null && settings != null)
        {
            refresh();
        }
    }

    /**
     * Updates the displayed board and settings, then refreshes color counts.
     *
     * @param board    current board state
     * @param settings active game settings
     */
    public void update(Board board, GameSettings settings)
    {
        this.board = board;
        this.settings = settings;
        refresh();
    }

    /**
     * Rebuilds the per-color remaining block rows from the current board.
     */
    private void refresh()
    {
        colorsPanel.removeAll();
        if (board == null || settings == null)
        {
            colorsPanel.revalidate();
            colorsPanel.repaint();
            return;
        }
        int[] counts = board.colorCounts();
        for (int i = 0; i < settings.numColors(); i++)
        {
            colorsPanel.add(createColorRow(i, counts[i]));
        }
        colorsPanel.revalidate();
        colorsPanel.repaint();
        updateMinimumSize();
    }

    /**
     * Expands the minimum size when additional color rows require more height.
     */
    private void updateMinimumSize()
    {
        JFrame owner = pinOwner();
        if (owner == null)
        {
            return;
        }
        int contentW = getContentPane().getPreferredSize().width + 24;
        int contentH = getContentPane().getPreferredSize().height + 40;
        int logicalW = Math.max(240, contentW);
        int logicalH = Math.max(300, contentH);
        Dimension min = UiScale.minimumSize(owner, logicalW, logicalH);
        setMinimumSize(min);
        if (getWidth() < min.width || getHeight() < min.height)
        {
            setSize(Math.max(getWidth(), min.width), Math.max(getHeight(), min.height));
        }
    }

    /**
     * Creates a JPanel containing a block preview and a label for a given color index and count.
     * 
     * @param colorIndex color index
     * @param count number of blocks of the color
     * @return JPanel containing a block preview and a label for the given color index and count
     */
    private JPanel createColorRow(int colorIndex, int count)
    {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row.add(new BlockPreviewPanel(colorIndex, settings.colorAt(colorIndex), settings.skin(),
                settings.enable3DAcceleration() && OpenGLGemCapability.isAvailable()));

        String label;
        if (settings.skin() == GameSettings.Skin.CLASSIC
                || settings.skin() == GameSettings.Skin.MODERN)
        {
            label = Messages.format("objectives.letterCount",
                    GameSettings.letterForColorIndex(colorIndex), count);
        }
        else
        {
            label = Messages.format("objectives.colorCount", colorIndex + 1, count);
        }
        row.add(new JLabel(label));
        return row;
    }
}
