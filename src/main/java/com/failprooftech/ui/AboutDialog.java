package com.failprooftech.ui;

import com.failprooftech.SameGame;
import com.failprooftech.i18n.Messages;

import javax.swing.GroupLayout;
import javax.swing.GroupLayout.Alignment;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.LayoutStyle.ComponentPlacement;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;

/**
 * Modal about dialog with application info and license link.
 */
public final class AboutDialog extends JDialog
{

    private static final String LICENSE_URL =
            "https://github.com/JeremyFail/SameGame/blob/master/LICENSE";
    private static final String WEBSITE_URL = "https://jeremyfail.dev";
    private static final Font FONT_TITLE = new Font("Tahoma", Font.BOLD, 24);
    private static final Font FONT_VERSION = new Font("Tahoma", Font.PLAIN, 18);
    private static final Font FONT_AUTHOR = new Font("Tahoma", Font.BOLD, 18);
    private static final Font FONT_INFO = new Font("Tahoma", Font.PLAIN, 14);
    private static final Font FONT_COPYRIGHT = new Font("Tahoma", Font.BOLD, 15);

    /**
     * Creates an about dialog for the application.
     *
     * @param owner owning frame
     */
    public AboutDialog(JFrame owner)
    {
        super(owner, Messages.get("about.title"), true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(450, 480));
        setMaximumSize(new Dimension(450, 480));
        setPreferredSize(new Dimension(450, 480));
        setResizable(false);

        JPanel aboutPanel = new JPanel();
        JPanel buttonPanel = new JPanel();

        JLabel lblTitle = centeredLabel(Messages.get("app.name"));
        lblTitle.setFont(FONT_TITLE);

        JLabel lblVersion = centeredLabel(Messages.format("app.version", SameGame.VERSION));
        lblVersion.setFont(FONT_VERSION);

        JLabel lblAuthor = centeredHtmlLabel(Messages.get("about.by"));
        lblAuthor.setFont(FONT_AUTHOR);

        JLabel lblInfo = centeredHtmlLabel(
                Messages.get("about.inspired") + "<br><br>" + Messages.get("about.bio"));
        lblInfo.setFont(FONT_INFO);

        JLabel lblWebsite = websiteLinkLabel(Messages.get("about.websiteLink"), WEBSITE_URL);
        lblWebsite.setFont(FONT_INFO);

        JLabel lblCopyright = centeredHtmlLabel(
                Messages.get("about.copyright") + "<br><br>" + Messages.get("about.license"));
        lblCopyright.setFont(FONT_COPYRIGHT);

        GroupLayout layout = new GroupLayout(aboutPanel);
        layout.setHorizontalGroup(
                layout.createParallelGroup(Alignment.LEADING)
                        .addGroup(layout.createSequentialGroup()
                                .addContainerGap()
                                .addGroup(layout.createParallelGroup(Alignment.LEADING)
                                        .addComponent(lblVersion, Alignment.TRAILING,
                                                GroupLayout.DEFAULT_SIZE, 424, Short.MAX_VALUE)
                                        .addComponent(lblTitle, Alignment.TRAILING,
                                                GroupLayout.DEFAULT_SIZE, 424, Short.MAX_VALUE)
                                        .addComponent(lblAuthor, GroupLayout.DEFAULT_SIZE, 424,
                                                Short.MAX_VALUE)
                                        .addComponent(lblInfo, GroupLayout.DEFAULT_SIZE, 424,
                                                Short.MAX_VALUE)
                                        .addComponent(lblWebsite, GroupLayout.DEFAULT_SIZE, 424,
                                                Short.MAX_VALUE)
                                        .addComponent(lblCopyright, GroupLayout.DEFAULT_SIZE, 424,
                                                Short.MAX_VALUE))
                                .addContainerGap()));
        layout.setVerticalGroup(
                layout.createParallelGroup(Alignment.LEADING)
                        .addGroup(layout.createSequentialGroup()
                                .addContainerGap()
                                .addComponent(lblTitle, GroupLayout.PREFERRED_SIZE, 29,
                                        GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.RELATED)
                                .addComponent(lblVersion, GroupLayout.PREFERRED_SIZE, 22,
                                        GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.UNRELATED)
                                .addComponent(lblAuthor, GroupLayout.PREFERRED_SIZE, 37,
                                        GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.UNRELATED)
                                .addComponent(lblInfo, GroupLayout.PREFERRED_SIZE, 116,
                                        GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.RELATED)
                                .addComponent(lblWebsite, GroupLayout.PREFERRED_SIZE, 22,
                                        GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.UNRELATED)
                                .addComponent(lblCopyright, GroupLayout.DEFAULT_SIZE, 119,
                                        Short.MAX_VALUE)
                                .addGap(33)));
        aboutPanel.setLayout(layout);

        FlowLayout buttonLayout = (FlowLayout) buttonPanel.getLayout();
        buttonLayout.setHgap(10);
        buttonLayout.setVgap(15);

        JButton closeButton = new JButton(Messages.get("about.button.close"));
        closeButton.addActionListener(e -> dispose());
        JButton licenseButton = new JButton(Messages.get("about.button.license"));
        licenseButton.addActionListener(e -> openUrl(LICENSE_URL));
        buttonPanel.add(closeButton);
        buttonPanel.add(licenseButton);

        getContentPane().setLayout(new BorderLayout(0, 0));
        getContentPane().add(aboutPanel);
        getContentPane().add(buttonPanel, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Creates a centered label.
     *
     * @param text text
     * @return centered label
     */
    private static JLabel centeredLabel(String text)
    {
        JLabel label = new JLabel(text);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    /**
     * Creates a centered HTML label.
     *
     * @param htmlBody html body
     * @return centered HTML label
     */
    private static JLabel centeredHtmlLabel(String htmlBody)
    {
        JLabel label = new JLabel("<html><center>" + htmlBody + "</center></html>");
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    /**
     * Creates a website link label.
     *
     * @param text text
     * @param url url
     * @return website link label
     */
    private static JLabel websiteLinkLabel(String text, String url)
    {
        JLabel label = centeredHtmlLabel("<u>" + text + "</u>");
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        label.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                openUrl(url);
            }
        });
        return label;
    }

    /**
     * Opens {@code url} in the default browser, or shows an error dialog on failure.
     *
     * @param url url
     */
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
            javax.swing.JOptionPane.showMessageDialog(null,
                    Messages.format("about.browserError", url),
                    Messages.get("about.browserErrorTitle"),
                    javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }
}
