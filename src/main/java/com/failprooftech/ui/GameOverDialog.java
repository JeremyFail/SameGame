package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;
import com.failprooftech.model.HighScoreEntry;
import com.failprooftech.persistence.HighScoreStorage;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.Consumer;

/**
 * Modal dialog shown when a game ends, with optional high score entry.
 */
public final class GameOverDialog extends JDialog
{

    /**
     * User choice after dismissing the game over dialog.
     */
    public enum Choice
    {
        /** Start a new game with current settings. */
        NEW_GAME,
        /** Restart the same board configuration. */
        PLAY_AGAIN,
        /** Close the dialog without starting a new game. */
        CLOSE
    }

    private Runnable scoreSavedListener;

    /**
     * Registers a callback invoked after a qualifying high score is saved.
     *
     * @param listener callback, or {@code null} to clear
     */
    public void setScoreSavedListener(Runnable listener)
    {
        this.scoreSavedListener = listener;
    }

    /**
     * Creates a game over dialog with optional high score entry fields.
     *
     * @param owner     owning frame
     * @param score     final score for this game
     * @param width     board width used for the high score record
     * @param height    board height used for the high score record
     * @param numColors number of colors used for the high score record
     * @param onChoice  callback invoked with the user's next action
     */
    public GameOverDialog(JFrame owner, int score, int width, int height, int numColors,
                          Consumer<Choice> onChoice)
    {
        super(owner, Messages.get("gameOver.title"), true);
        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 8, 4, 8);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        add(new JLabel(Messages.format("gameOver.finalScore", score)), gbc);

        boolean qualifies = HighScoreStorage.qualifies(score);

        // High score name/initials entry when the score qualifies
        if (qualifies)
        {
            gbc.gridy++;
            gbc.gridwidth = 2;
            add(new JLabel(Messages.get("gameOver.newHighScore")), gbc);

            gbc.gridy++;
            gbc.gridwidth = 1;
            gbc.anchor = GridBagConstraints.EAST;
            add(new JLabel(Messages.get("gameOver.label.name")), gbc);
            gbc.gridx = 1;
            gbc.anchor = GridBagConstraints.WEST;
            JTextField nameField = new JTextField(16);
            add(nameField, gbc);

            gbc.gridx = 0;
            gbc.gridy++;
            gbc.anchor = GridBagConstraints.EAST;
            add(new JLabel(Messages.get("gameOver.label.initials")), gbc);
            gbc.gridx = 1;
            gbc.anchor = GridBagConstraints.WEST;
            JTextField initialsField = new JTextField(4);
            add(initialsField, gbc);

            gbc.gridx = 0;
            gbc.gridy++;
            gbc.gridwidth = 2;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            add(buildButtons(nameField, initialsField, score, width, height, numColors, onChoice), gbc);
        }
        else
        {
            gbc.gridy++;
            gbc.gridwidth = 2;
            add(buildButtons(null, null, score, width, height, numColors, onChoice), gbc);
        }

        pack();
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    /**
     * Builds action buttons; saves a qualifying high score before invoking {@code onChoice}.
     *
     * @param nameField name field
     * @param initialsField initials field
     * @param score score
     * @param width width
     * @param height height
     * @param numColors number of colors
     * @param onChoice on choice
     * @return buttons panel
     */
    private JPanel buildButtons(JTextField nameField, JTextField initialsField,
                                int score, int width, int height, int numColors,
                                Consumer<Choice> onChoice)
    {
        JPanel buttons = new JPanel();
        JButton newGame = new JButton(Messages.get("gameOver.button.newGame"));
        JButton playAgain = new JButton(Messages.get("gameOver.button.playAgain"));
        JButton close = new JButton(Messages.get("gameOver.button.close"));

        // Save qualifying high score before proceeding
        Runnable saveAndProceed = () ->
        {
            if (nameField != null && initialsField != null)
            {
                String n = nameField.getText().trim();
                String i = initialsField.getText().trim();
                if (!n.isEmpty() && !i.isEmpty())
                {
                    HighScoreStorage.add(new HighScoreEntry(n, i, score, width, height, numColors));
                    if (scoreSavedListener != null)
                    {
                        scoreSavedListener.run();
                    }
                }
            }
        };

        newGame.addActionListener(e ->
        {
            saveAndProceed.run();
            dispose();
            onChoice.accept(Choice.NEW_GAME);
        });
        playAgain.addActionListener(e ->
        {
            saveAndProceed.run();
            dispose();
            onChoice.accept(Choice.PLAY_AGAIN);
        });
        close.addActionListener(e ->
        {
            saveAndProceed.run();
            dispose();
            onChoice.accept(Choice.CLOSE);
        });

        buttons.add(newGame);
        buttons.add(playAgain);
        buttons.add(close);
        return buttons;
    }
}
