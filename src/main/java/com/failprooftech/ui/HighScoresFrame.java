package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;
import com.failprooftech.model.HighScoreEntry;
import com.failprooftech.persistence.HighScoreStorage;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;

/**
 * Standalone frame displaying the top ten high scores.
 */
public final class HighScoresFrame extends JFrame
{

    private static final int MIN_LOGICAL_WIDTH = 420;
    private static final int MIN_LOGICAL_HEIGHT = 260;

    private final JLabel headerLabel = new JLabel();
    private final DefaultTableModel tableModel = new DefaultTableModel(new String[7], 0)
    {
        @Override
        public boolean isCellEditable(int row, int column)
        {
            return false;
        }
    };

    /**
     * Creates a high scores frame.
     *
     * @param owner owning frame used for DPI scaling reference
     */
    public HighScoresFrame(JFrame owner)
    {
        super(Messages.get("highScores.title"));
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        AppIcons.applyTo(this);

        // Score table with fixed column widths
        JTable table = new JTable(tableModel);
        table.getColumnModel().getColumn(0).setPreferredWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(60);
        table.getColumnModel().getColumn(3).setPreferredWidth(60);
        table.getColumnModel().getColumn(4).setPreferredWidth(60);
        table.getColumnModel().getColumn(5).setPreferredWidth(50);
        table.getColumnModel().getColumn(6).setPreferredWidth(120);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(headerLabel, BorderLayout.NORTH);
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        setJMenuBar(createMenuBar());
        setContentPane(content);
        setSize(new Dimension(520, 320));
        UiScale.applyMinimumSize(this, owner, MIN_LOGICAL_WIDTH, MIN_LOGICAL_HEIGHT);
        applyLocale();
    }

    /**
     * Reloads localized frame text and column headers.
     */
    public void applyLocale()
    {
        setTitle(Messages.get("highScores.title"));
        headerLabel.setText(Messages.get("highScores.header"));
        tableModel.setColumnIdentifiers(new String[]{
                Messages.get("highScores.column.rank"),
                Messages.get("highScores.column.name"),
                Messages.get("highScores.column.initials"),
                Messages.get("highScores.column.score"),
                Messages.get("highScores.column.board"),
                Messages.get("highScores.column.colors"),
                Messages.get("highScores.column.date")
        });
        setJMenuBar(createMenuBar());
    }

    /**
     * Builds the File menu with a clear-high-scores action.
     * 
     * @return created menu bar
     */
    private JMenuBar createMenuBar()
    {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu(Messages.get("highScores.menu.file"));
        JMenuItem clear = new JMenuItem(Messages.get("highScores.menu.clear"));
        clear.addActionListener(e -> confirmClearHighScores());
        file.add(clear);
        bar.add(file);
        return bar;
    }

    /**
     * Prompts for confirmation before clearing stored high scores.
     */
    private void confirmClearHighScores()
    {
        int result = JOptionPane.showConfirmDialog(this,
                Messages.get("highScores.clear.confirm"),
                Messages.get("highScores.clear.title"),
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (result == JOptionPane.OK_OPTION)
        {
            HighScoreStorage.clear();
            refresh();
        }
    }

    /**
     * Reloads high scores from storage and refreshes the table.
     */
    public void refresh()
    {
        tableModel.setRowCount(0);
        List<HighScoreEntry> entries = HighScoreStorage.load();
        int rank = 1;
        for (HighScoreEntry entry : entries)
        {
            tableModel.addRow(new Object[]{
                    rank++,
                    entry.name(),
                    entry.initials(),
                    entry.score(),
                    entry.boardDescription(),
                    entry.numColors(),
                    entry.date()
            });
        }
    }
}
