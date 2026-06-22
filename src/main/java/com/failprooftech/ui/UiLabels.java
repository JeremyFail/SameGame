package com.failprooftech.ui;

import com.failprooftech.i18n.Messages;
import com.failprooftech.model.GameSettings;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import java.util.function.Function;

/**
 * Friendly display labels for settings enums used in combo boxes and menus.
 */
public final class UiLabels
{

    private UiLabels()
    {
    }

    /**
     * Returns a user-facing label for a board size preset.
     *
     * @param preset the preset
     * @return display label
     */
    public static String label(GameSettings.BoardSizePreset preset)
    {
        return Messages.get("enum.boardSizePreset." + preset.name());
    }

    /**
     * Returns a user-facing label for a generation difficulty level.
     *
     * @param difficulty the difficulty
     * @return display label
     */
    public static String label(GameSettings.GenerationDifficulty difficulty)
    {
        return Messages.get("enum.generationDifficulty." + difficulty.name());
    }

    /**
     * Returns a user-facing label for a tile skin.
     *
     * @param skin the skin
     * @return display label
     */
    public static String label(GameSettings.Skin skin)
    {
        return Messages.get("enum.skin." + skin.name());
    }

    /**
     * Returns a user-facing label for a UI theme.
     *
     * @param theme the theme
     * @return display label
     */
    public static String label(GameSettings.UiTheme theme)
    {
        return Messages.get("enum.uiTheme." + theme.name());
    }

    /**
     * Returns a user-facing label for a board background.
     *
     * @param background the background style
     * @return display label
     */
    public static String label(GameSettings.Background background)
    {
        return Messages.get("enum.background." + background.name());
    }

    /**
     * Returns a user-facing label for a language code.
     *
     * @param languageCode language code
     * @return display label
     */
    public static String languageLabel(String languageCode)
    {
        return com.failprooftech.i18n.LocaleCatalog.availableLanguages()
                .getOrDefault(languageCode, languageCode);
    }

    /**
     * Creates a combo box whose items show friendly labels while storing enum values.
     *
     * @param values        enum constants
     * @param labelFunction function mapping each value to a display string
     * @param selected      initially selected value
     * @param <E>           enum type
     * @return configured combo box
     */
    @SafeVarargs
    public static <E> JComboBox<E> enumComboBox(E selected, Function<E, String> labelFunction, E... values)
    {
        JComboBox<E> box = new JComboBox<>(values);
        box.setRenderer(new DefaultListCellRenderer()
        {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean isSelected,
                                                                   boolean cellHasFocus)
            {
                @SuppressWarnings("unchecked")
                E item = (E) value;
                String text = item == null ? "" : labelFunction.apply(item);
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });
        box.setSelectedItem(selected);
        return box;
    }
}
