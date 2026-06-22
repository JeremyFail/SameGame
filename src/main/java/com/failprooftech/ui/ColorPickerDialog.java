package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;

import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.colorchooser.AbstractColorChooserPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.function.Consumer;

/**
 * Modal dialog for choosing a single color with Swatches, HSV, and RGB tabs.
 */
public final class ColorPickerDialog extends JDialog
{

    /**
     * Creates a color picker dialog with save and cancel actions.
     *
     * @param owner        owning frame
     * @param initialColor color shown when the dialog opens
     * @param onSave       callback invoked with the chosen color when the user saves
     */
    public ColorPickerDialog(JFrame owner, Color initialColor, Consumer<Color> onSave)
    {
        super(owner, Messages.get("colorPicker.title"), true);

        JColorChooser chooser = new JColorChooser(initialColor);
        removeHslAndCmykTabs(chooser);
        add(chooser, BorderLayout.CENTER);

        // Save / cancel actions
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton save = new JButton(Messages.get("button.save"));
        JButton cancel = new JButton(Messages.get("button.cancel"));
        save.addActionListener(e ->
        {
            onSave.accept(chooser.getColor());
            dispose();
        });
        cancel.addActionListener(e -> dispose());
        buttons.add(save);
        buttons.add(cancel);
        add(buttons, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Removes the HSL and CMYK tabs from the default color chooser panels.
     *
     * @param chooser color chooser to trim
     */
    private static void removeHslAndCmykTabs(JColorChooser chooser)
    {
        for (AbstractColorChooserPanel panel : chooser.getChooserPanels())
        {
            switch (panel.getDisplayName())
            {
                case "HSL", "CMYK" -> chooser.removeChooserPanel(panel);
            }
        }
    }
}
