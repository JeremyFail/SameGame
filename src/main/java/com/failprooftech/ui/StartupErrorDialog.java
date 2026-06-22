package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;

/**
 * Modal dialog shown when the application fails to start or hits an unrecoverable error.
 */
final class StartupErrorDialog extends JDialog
{

    private static final String GITHUB_ISSUES_URL = "https://github.com/JeremyFail/SameGame/issues";

    private final String errorText;

    /**
     * @param error       the failure to display
     * @param onTryAgain  action invoked when the user chooses Try Again
     */
    private StartupErrorDialog(Throwable error, Runnable onTryAgain)
    {
        super((java.awt.Frame) null, Messages.get("startupError.title"), true);
        AppIcons.applyTo(this);
        this.errorText = formatError(error);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(12, 12));

        // Summary and help text
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));

        JLabel summary = new JLabel("<html>" + Messages.get("startupError.summary") + "</html>");
        content.add(summary, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        String exceptionName = error.getClass().getSimpleName();
        if (exceptionName.isEmpty())
        {
            exceptionName = error.getClass().getName();
        }
        center.add(new JLabel(Messages.format("startupError.exception", exceptionName)), BorderLayout.NORTH);
        center.add(createHelpPane(), BorderLayout.CENTER);
        center.add(new JLabel("<html><body style='width:420px;color:gray'>"
                + Messages.get("startupError.tryAgainHint") + "</body></html>"), BorderLayout.SOUTH);
        content.add(center, BorderLayout.CENTER);

        // Collapsible stack trace
        JTextArea details = new JTextArea(errorText);
        details.setEditable(false);
        details.setFont(new Font(Font.MONOSPACED, Font.PLAIN, details.getFont().getSize()));
        JScrollPane detailsScroll = new JScrollPane(details);
        detailsScroll.setPreferredSize(new Dimension(460, 180));
        detailsScroll.setVisible(false);

        JButton toggleDetails = new JButton(Messages.get("startupError.showDetails"));
        toggleDetails.addActionListener(e ->
        {
            boolean show = !detailsScroll.isVisible();
            detailsScroll.setVisible(show);
            toggleDetails.setText(Messages.get(show ? "startupError.hideDetails" : "startupError.showDetails"));
            pack();
        });

        JPanel detailsPanel = new JPanel(new BorderLayout(4, 4));
        detailsPanel.add(toggleDetails, BorderLayout.NORTH);
        detailsPanel.add(detailsScroll, BorderLayout.CENTER);
        content.add(detailsPanel, BorderLayout.SOUTH);

        add(content, BorderLayout.CENTER);

        // Cancel, try again, and copy-error actions
        JPanel buttons = new JPanel(new BorderLayout(8, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));

        JButton cancel = new JButton(Messages.get("startupError.button.cancel"));
        cancel.addActionListener(e ->
        {
            dispose();
            System.exit(0);
        });

        JButton tryAgain = new JButton(Messages.get("startupError.button.tryAgain"));
        tryAgain.addActionListener(e ->
        {
            dispose();
            onTryAgain.run();
        });

        JButton copyError = new JButton(Messages.get("startupError.button.copyError"));
        copyError.addActionListener(e -> copyToClipboard(errorText));

        buttons.add(cancel, BorderLayout.WEST);
        buttons.add(tryAgain, BorderLayout.CENTER);
        buttons.add(copyError, BorderLayout.EAST);
        add(buttons, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                System.exit(0);
            }
        });

        pack();
        setLocationRelativeTo(null);
        setResizable(true);
    }

    /**
     * Shows the error dialog on the EDT.
     *
     * @param error       the failure to display
     * @param onTryAgain  action invoked when the user chooses Try Again
     */
    static void show(Throwable error, Runnable onTryAgain)
    {
        Runnable showDialog = () ->
        {
            StartupErrorDialog dialog = new StartupErrorDialog(error, onTryAgain);
            dialog.setVisible(true);
        };
        if (SwingUtilities.isEventDispatchThread())
        {
            showDialog.run();
        }
        else
        {
            SwingUtilities.invokeLater(showDialog);
        }
    }

    /** Builds the GitHub issues help pane with a clickable link. */
    private static JEditorPane createHelpPane()
    {
        String linkText = Messages.get("startupError.helpLink");
        String html = "<html><body style='width:420px;font-family:sans-serif;font-size:small'>"
                + escapeHtml(Messages.get("startupError.helpBeforeLink"))
                + " <a href=\"" + GITHUB_ISSUES_URL + "\">" + escapeHtml(linkText) + "</a> "
                + escapeHtml(Messages.get("startupError.helpAfterLink"))
                + "</body></html>";

        JEditorPane pane = new JEditorPane();
        pane.setContentType("text/html");
        pane.setText(html);
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.addHyperlinkListener(e ->
        {
            if (HyperlinkEvent.EventType.ACTIVATED.equals(e.getEventType()))
            {
                openUrl(e.getURL().toString());
            }
        });
        return pane;
    }

    /** Escapes HTML metacharacters in user-facing text. */
    private static String escapeHtml(String text)
    {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Opens {@code url} in the default browser, or shows an error dialog on failure. */
    private static void openUrl(String url)
    {
        try
        {
            if (Desktop.isDesktopSupported())
            {
                Desktop.getDesktop().browse(new URI(url));
            }
        }
        catch (Exception ex)
        {
            JOptionPane.showMessageDialog(null,
                    Messages.format("about.browserError", url),
                    Messages.get("about.browserErrorTitle"),
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Formats {@code error} as a full stack trace string. */
    private static String formatError(Throwable error)
    {
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    /** Copies {@code text} to the system clipboard. */
    private static void copyToClipboard(String text)
    {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
    }
}
