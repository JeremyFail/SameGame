package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Non-modal help dialog with navigable topic pages.
 */
public final class HelpFrame extends JDialog
{

    private final JTextArea contentArea = new JTextArea();
    private JList<String> nav;

    /**
     * Creates a help dialog with a topic list and content pane.
     *
     * @param owner owning frame
     */
    public HelpFrame(JFrame owner)
    {
        super(owner, Messages.get("help.title"), false);
        AppIcons.applyTo(this);
        setLayout(new BorderLayout());
        buildContent();
        setSize(new Dimension(640, 480));
        setLocationRelativeTo(owner);
    }

    /**
     * Reloads help topics for the active language.
     */
    public void applyLocale()
    {
        setTitle(Messages.get("help.title"));
        buildContent();
    }

    /** Rebuilds the navigation list and content area from localized help pages. */
    private void buildContent()
    {
        getContentPane().removeAll();
        Map<String, String> pages = buildHelpPages();
        String[] titles = pages.keySet().toArray(new String[0]);

        // Topic navigation list
        nav = new JList<>(titles);
        nav.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        nav.setFixedCellHeight(28);
        nav.setBorder(new EmptyBorder(8, 8, 8, 8));

        // Read-only content pane
        contentArea.setEditable(false);
        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        contentArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        contentArea.setBorder(new EmptyBorder(12, 12, 12, 12));

        nav.addListSelectionListener(e ->
        {
            if (!e.getValueIsAdjusting())
            {
                String selected = nav.getSelectedValue();
                if (selected != null)
                {
                    contentArea.setText(pages.get(selected));
                    contentArea.setCaretPosition(0);
                }
            }
        });

        // Split layout and close button
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(nav), new JScrollPane(contentArea));
        split.setDividerLocation(180);
        split.setResizeWeight(0.25);
        add(split, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton close = new JButton(Messages.get("help.close"));
        close.addActionListener(e -> setVisible(false));
        bottom.add(close);
        add(bottom, BorderLayout.SOUTH);

        nav.setSelectedIndex(0);
        revalidate();
        repaint();
    }

    /** Returns localized help topics in display order. */
    private static Map<String, String> buildHelpPages()
    {
        Map<String, String> pages = new LinkedHashMap<>();
        pages.put(Messages.get("help.page.howToPlay.title"),
                Messages.get("help.page.howToPlay.body"));
        pages.put(Messages.get("help.page.tips.title"),
                Messages.get("help.page.tips.body"));
        pages.put(Messages.get("help.page.options.title"),
                Messages.get("help.page.options.body"));
        return pages;
    }
}
