package com.failprooftech.ui;

import com.failprooftech.i18n.LocaleCatalog;
import com.failprooftech.i18n.Messages;
import com.failprooftech.model.GameSettings;
import com.failprooftech.sound.SoundManager;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;
import javax.swing.event.ChangeListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Modal dialog for advanced game and appearance settings organized in tabs.
 */
public final class AdvancedOptionsDialog extends JDialog
{

    private static final Dimension FIXED_SIZE = new Dimension(500, 500);

    /** Tab index for the Gameplay panel. */
    public static final int TAB_GAMEPLAY = 1;

    private final GameSettings workingCopy;
    private final GameSettings original;
    private final boolean gameHasScore;
    private final SoundManager soundManager;
    private final Consumer<GameSettings> onSave;

    private JComboBox<GameSettings.BoardSizePreset> sizePresetBox;
    private JPanel sizeSection;
    private JTabbedPane tabs;
    private JTextField widthField;
    private JTextField heightField;
    private JSlider appearanceColorSlider;
    private JSlider gameplayColorSlider;
    private JComboBox<GameSettings.GenerationDifficulty> difficultyBox;
    private JSlider randomnessSlider;
    private JLabel randomnessValueLabel;
    private JCheckBox timerEnabledBox;
    private JSpinner timerSpinner;
    private JCheckBox animationsEnabledBox;
    private JComboBox<GameSettings.Skin> skinBox;
    private JComboBox<GameSettings.UiTheme> themeBox;
    private JComboBox<GameSettings.Background> backgroundBox;
    private JComboBox<String> languageBox;
    private JCheckBox soundEnabledBox;
    private JSlider soundEffectsVolumeSlider;
    private JLabel soundEffectsVolumeLabel;
    private JCheckBox backgroundMusicEnabledBox;
    private JSlider backgroundMusicVolumeSlider;
    private JLabel backgroundMusicVolumeLabel;
    private final JPanel blockPreviews = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final Color[] workingColors;

    private boolean syncingColorSliders;
    private boolean saved;

    /**
     * Creates an advanced options dialog initialized from the given settings.
     *
     * @param owner         owning frame
     * @param settings      current settings to edit
     * @param gameHasScore  whether an in-progress game has a non-zero score
     * @param soundManager  sound manager used for live volume preview
     * @param onSave        callback invoked with saved settings when the user confirms
     */
    public AdvancedOptionsDialog(JFrame owner, GameSettings settings, boolean gameHasScore,
                                 SoundManager soundManager, Consumer<GameSettings> onSave)
    {
        this(owner, settings, gameHasScore, soundManager, onSave, 0);
    }

    /**
     * Creates an advanced options dialog and selects the given tab on open.
     *
     * @param owner         owning frame
     * @param settings      current settings to edit
     * @param gameHasScore  whether an in-progress game has a non-zero score
     * @param soundManager  sound manager used for live volume preview
     * @param onSave        callback invoked with saved settings when the user confirms
     * @param initialTab    tab index to select on open
     */
    public AdvancedOptionsDialog(JFrame owner, GameSettings settings, boolean gameHasScore,
                                 SoundManager soundManager, Consumer<GameSettings> onSave, int initialTab)
    {
        super(owner, Messages.get("advanced.title"), true);
        this.original = settings;
        this.workingCopy = settings.clone();
        this.gameHasScore = gameHasScore;
        this.soundManager = soundManager;
        this.onSave = onSave;
        this.workingColors = workingCopy.tileColors();

        setLayout(new BorderLayout(8, 8));

        // Tabbed settings panels
        tabs = new JTabbedPane();
        tabs.addTab(Messages.get("advanced.tab.appearance"), buildAppearanceTab());
        tabs.addTab(Messages.get("advanced.tab.gameplay"), buildGameplayTab());
        tabs.addTab(Messages.get("advanced.tab.sound"), buildSoundTab());
        add(tabs, BorderLayout.CENTER);

        // Save / cancel actions
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        JButton save = new JButton(Messages.get("advanced.button.save"));
        JButton cancel = new JButton(Messages.get("advanced.button.cancel"));
        save.addActionListener(e -> handleSave());
        cancel.addActionListener(e -> handleCancel());
        buttons.add(save);
        buttons.add(cancel);
        add(buttons, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                if (!saved)
                {
                    restoreSoundSettings();
                }
            }
        });

        // Wire dependent controls and initialize field state
        sizePresetBox.addActionListener(e -> updateSizeFields());
        skinBox.addActionListener(e -> refreshBlockPreviews());
        timerEnabledBox.addActionListener(e -> timerSpinner.setEnabled(timerEnabledBox.isSelected()));

        attachDimensionClamping(widthField);
        attachDimensionClamping(heightField);

        updateSizeFields();
        refreshBlockPreviews();
        updateRandomnessLabel();
        timerSpinner.setEnabled(timerEnabledBox.isSelected());

        if (initialTab >= 0 && initialTab < tabs.getTabCount())
        {
            tabs.setSelectedIndex(initialTab);
        }

        setResizable(false);
        setSize(FIXED_SIZE);
        setLocationRelativeTo(owner);
    }

    /**
     * Selects custom board size on the Gameplay tab and draws attention to the size controls.
     * Used when the main window prompts the user to configure a custom board size.
     */
    public void focusCustomBoardSize()
    {
        tabs.setSelectedIndex(TAB_GAMEPLAY);
        sizePresetBox.setSelectedItem(GameSettings.BoardSizePreset.CUSTOM);
        updateSizeFields();
        Color accent = new Color(0x3399FF);
        sizeSection.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 2),
                BorderFactory.createTitledBorder(Messages.get("advanced.section.size"))));
        sizePresetBox.requestFocusInWindow();
    }

    /**
     * Builds the Appearance tab: theme, skin, colors, and language.
     *
     * @return appearance tab panel
     */
    private JPanel buildAppearanceTab()
    {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = sectionConstraints();
        int row = 0;

        // Animation and theme controls
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        animationsEnabledBox = new JCheckBox(Messages.get("advanced.label.animations"),
                workingCopy.animationsEnabled());
        panel.add(animationsEnabledBox, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = row;
        panel.add(new JLabel(Messages.get("advanced.label.uiTheme")), gbc);
        gbc.gridx = 1;
        themeBox = UiLabels.enumComboBox(workingCopy.uiTheme(), UiLabels::label, GameSettings.UiTheme.values());
        panel.add(themeBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = ++row;
        panel.add(new JLabel(Messages.get("advanced.label.background")), gbc);
        gbc.gridx = 1;
        backgroundBox = UiLabels.enumComboBox(workingCopy.background(), UiLabels::label,
                GameSettings.Background.values());
        panel.add(backgroundBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = ++row;
        panel.add(new JLabel(Messages.get("advanced.label.skin")), gbc);
        gbc.gridx = 1;
        skinBox = UiLabels.enumComboBox(workingCopy.skin(), UiLabels::label, GameSettings.Skin.values());
        panel.add(skinBox, gbc);

        // Color count slider and clickable block previews
        gbc.gridx = 0;
        gbc.gridy = ++row;
        panel.add(new JLabel(Messages.get("advanced.label.numColors")), gbc);
        gbc.gridx = 1;
        appearanceColorSlider = createColorSlider(true);
        panel.add(appearanceColorSlider, gbc);

        gbc.gridx = 0;
        gbc.gridy = ++row;
        gbc.gridwidth = 2;
        panel.add(new JLabel(Messages.get("advanced.label.blocks")), gbc);

        gbc.gridy = ++row;
        panel.add(blockPreviews, gbc);

        gbc.gridy = ++row;
        JButton resetColors = new JButton(Messages.get("advanced.button.resetColors"));
        resetColors.addActionListener(e ->
        {
            Color[] defaults = GameSettings.defaultColors();
            System.arraycopy(defaults, 0, workingColors, 0, workingColors.length);
            refreshBlockPreviews();
        });
        panel.add(resetColors, gbc);

        // Language selector
        gbc.gridy = ++row;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(16, 4, 4, 4);
        panel.add(new JSeparator(), gbc);

        gbc.gridy = ++row;
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        panel.add(new JLabel(Messages.get("advanced.label.language")), gbc);
        gbc.gridx = 1;
        languageBox = createLanguageComboBox(workingCopy.languageCode());
        panel.add(languageBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = ++row;
        gbc.gridwidth = 2;
        gbc.weighty = 1.0;
        panel.add(new JPanel(), gbc);

        return panel;
    }

    /**
     * Builds the Gameplay tab: difficulty, board size, and timer.
     *
     * @return gameplay tab panel
     */
    private JPanel buildGameplayTab()
    {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = sectionConstraints();
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        int row = 0;

        // Difficulty and randomness
        JPanel difficultySection = new JPanel(new GridBagLayout());
        difficultySection.setBorder(new TitledBorder(Messages.get("advanced.section.difficulty")));
        GridBagConstraints dgbc = sectionConstraints();

        dgbc.gridy = 0;
        difficultySection.add(new JLabel(Messages.get("advanced.label.difficulty")), dgbc);
        dgbc.gridx = 1;
        difficultyBox = UiLabels.enumComboBox(workingCopy.generationDifficulty(),
                UiLabels::label, GameSettings.GenerationDifficulty.values());
        difficultySection.add(difficultyBox, dgbc);

        dgbc.gridx = 0;
        dgbc.gridy = 1;
        difficultySection.add(new JLabel(Messages.get("advanced.label.randomness")), dgbc);
        dgbc.gridx = 1;
        JPanel randomnessPanel = new JPanel(new BorderLayout(6, 0));
        randomnessSlider = new JSlider(0, 100, workingCopy.randomness());
        randomnessSlider.setMajorTickSpacing(25);
        randomnessSlider.setMinorTickSpacing(5);
        randomnessSlider.setPaintTicks(true);
        randomnessSlider.addChangeListener(e -> updateRandomnessLabel());
        randomnessValueLabel = createFixedWidthNumberLabel();
        randomnessPanel.add(randomnessSlider, BorderLayout.CENTER);
        randomnessPanel.add(randomnessValueLabel, BorderLayout.EAST);
        difficultySection.add(randomnessPanel, dgbc);
        updateRandomnessLabel();

        dgbc.gridx = 0;
        dgbc.gridy = 2;
        difficultySection.add(new JLabel(Messages.get("advanced.label.numColors")), dgbc);
        dgbc.gridx = 1;
        gameplayColorSlider = createColorSlider(false);
        difficultySection.add(gameplayColorSlider, dgbc);

        gbc.gridy = row++;
        panel.add(difficultySection, gbc);

        // Board size preset and custom dimensions
        JPanel sizeSection = new JPanel(new GridBagLayout());
        this.sizeSection = sizeSection;
        sizeSection.setBorder(new TitledBorder(Messages.get("advanced.section.size")));
        GridBagConstraints sgbc = sectionConstraints();

        sgbc.gridy = 0;
        sizeSection.add(new JLabel(Messages.get("advanced.label.size")), sgbc);
        sgbc.gridx = 1;
        sizePresetBox = UiLabels.enumComboBox(workingCopy.boardSizePreset(),
                UiLabels::label, GameSettings.BoardSizePreset.values());
        sizeSection.add(sizePresetBox, sgbc);

        sgbc.gridx = 0;
        sgbc.gridy = 1;
        sizeSection.add(new JLabel(Messages.get("advanced.label.length")), sgbc);
        sgbc.gridx = 1;
        widthField = new JTextField(String.valueOf(workingCopy.boardWidth()), 6);
        sizeSection.add(widthField, sgbc);

        sgbc.gridx = 0;
        sgbc.gridy = 2;
        sizeSection.add(new JLabel(Messages.get("advanced.label.height")), sgbc);
        sgbc.gridx = 1;
        heightField = new JTextField(String.valueOf(workingCopy.boardHeight()), 6);
        sizeSection.add(heightField, sgbc);

        gbc.gridy = row++;
        panel.add(sizeSection, gbc);

        // Optional countdown timer
        JPanel timerSection = new JPanel(new GridBagLayout());
        timerSection.setBorder(new TitledBorder(Messages.get("advanced.section.timer")));
        GridBagConstraints tgbc = sectionConstraints();

        tgbc.gridy = 0;
        tgbc.gridwidth = 2;
        timerEnabledBox = new JCheckBox(Messages.get("advanced.label.timerEnabled"), workingCopy.timerEnabled());
        timerSection.add(timerEnabledBox, tgbc);

        tgbc.gridwidth = 1;
        tgbc.gridy = 1;
        tgbc.gridx = 0;
        timerSection.add(new JLabel(Messages.get("advanced.label.timeLimit")), tgbc);
        tgbc.gridx = 1;
        timerSpinner = new JSpinner(new SpinnerNumberModel(
                workingCopy.timerSeconds(), 1, 3600, 15));
        timerSection.add(timerSpinner, tgbc);

        gbc.gridy = row++;
        panel.add(timerSection, gbc);

        gbc.gridy = row;
        gbc.weighty = 1.0;
        panel.add(new JPanel(), gbc);

        return panel;
    }

    /**
     * Creates a color-count slider that stays in sync with the slider on the other tab.
     *
     * @param isAppearanceTab {@code true} for the Appearance tab slider
     * @return configured slider
     */
    private JSlider createColorSlider(boolean isAppearanceTab)
    {
        JSlider slider = new JSlider(GameSettings.MIN_COLORS, GameSettings.MAX_COLORS, workingCopy.numColors());
        slider.setMajorTickSpacing(1);
        slider.setPaintTicks(true);
        slider.setPaintLabels(true);
        ChangeListener listener = e ->
        {
            if (syncingColorSliders)
            {
                return;
            }
            syncingColorSliders = true;
            int value = slider.getValue();
            if (isAppearanceTab)
            {
                gameplayColorSlider.setValue(value);
            }
            else
            {
                appearanceColorSlider.setValue(value);
            }
            syncingColorSliders = false;
            refreshBlockPreviews();
        };
        slider.addChangeListener(listener);
        return slider;
    }

    /**
     * Returns the number of colors value.
     *
     * @return number of colors value
     */
    private int numColorsValue()
    {
        return appearanceColorSlider.getValue();
    }

    /**
     * Builds the Sound tab.
     *
     * @return sound tab panel
     */
    private JPanel buildSoundTab()
    {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = sectionConstraints();
        gbc.gridwidth = 2;
        gbc.weighty = 0;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        soundEnabledBox = new JCheckBox(Messages.get("advanced.label.soundEnabled"), workingCopy.soundEnabled());
        panel.add(soundEnabledBox, gbc);

        gbc.gridy = 1;
        gbc.gridwidth = 1;
        gbc.weightx = 0.3;
        panel.add(new JLabel(Messages.get("advanced.label.soundEffectsVolume")), gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.7;
        JPanel effectsVolumePanel = new JPanel(new BorderLayout(6, 0));
        soundEffectsVolumeSlider = createVolumeSlider(workingCopy.soundEffectsVolume());
        soundEffectsVolumeSlider.addChangeListener(e ->
        {
            updateSoundEffectsVolumeLabel();
            if (!soundEffectsVolumeSlider.getValueIsAdjusting())
            {
                previewSoundEffectsVolume();
            }
        });
        soundEffectsVolumeLabel = createFixedWidthPercentLabel();
        effectsVolumePanel.add(soundEffectsVolumeSlider, BorderLayout.CENTER);
        effectsVolumePanel.add(soundEffectsVolumeLabel, BorderLayout.EAST);
        panel.add(effectsVolumePanel, gbc);
        updateSoundEffectsVolumeLabel();

        if (SoundManager.isBackgroundMusicAvailable())
        {
            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.gridwidth = 2;
            gbc.weightx = 0;
            backgroundMusicEnabledBox = new JCheckBox(Messages.get("advanced.label.backgroundMusicEnabled"),
                    workingCopy.backgroundMusicEnabled());
            backgroundMusicEnabledBox.addActionListener(e ->
            {
                updateMusicControlsEnabled();
                applyLiveSoundSettings();
            });
            panel.add(backgroundMusicEnabledBox, gbc);

            gbc.gridy = 3;
            gbc.gridwidth = 1;
            gbc.weightx = 0.3;
            panel.add(new JLabel(Messages.get("advanced.label.backgroundMusicVolume")), gbc);
            gbc.gridx = 1;
            gbc.weightx = 0.7;
            JPanel backgroundVolumePanel = new JPanel(new BorderLayout(6, 0));
            backgroundMusicVolumeSlider = createVolumeSlider(workingCopy.backgroundMusicVolume());
            backgroundMusicVolumeSlider.addChangeListener(e ->
            {
                updateBackgroundMusicVolumeLabel();
                applyLiveBackgroundMusicVolume();
            });
            backgroundMusicVolumeLabel = createFixedWidthPercentLabel();
            backgroundVolumePanel.add(backgroundMusicVolumeSlider, BorderLayout.CENTER);
            backgroundVolumePanel.add(backgroundMusicVolumeLabel, BorderLayout.EAST);
            panel.add(backgroundVolumePanel, gbc);
            updateBackgroundMusicVolumeLabel();
            updateMusicControlsEnabled();
        }

        gbc.gridx = 0;
        gbc.gridy = GridBagConstraints.RELATIVE;
        gbc.gridwidth = 2;
        gbc.weighty = 1.0;
        panel.add(new JPanel(), gbc);

        return panel;
    }

    /**
     * Creates a volume slider.
     *
     * @param initialValue initial value
     * @return volume slider
     */
    private static JSlider createVolumeSlider(int initialValue)
    {
        JSlider slider = new JSlider(GameSettings.MIN_SOUND_VOLUME, GameSettings.MAX_SOUND_VOLUME, initialValue);
        slider.setMajorTickSpacing(25);
        slider.setMinorTickSpacing(5);
        slider.setPaintTicks(true);
        return slider;
    }

    /**
     * Updates the sound effects volume label.
     */
    private void updateSoundEffectsVolumeLabel()
    {
        soundEffectsVolumeLabel.setText(Messages.format("advanced.label.volumePercent",
                soundEffectsVolumeSlider.getValue()));
    }

    /**
     * Updates the background music volume label.
     */
    private void updateBackgroundMusicVolumeLabel()
    {
        if (backgroundMusicVolumeLabel != null)
        {
            backgroundMusicVolumeLabel.setText(Messages.format("advanced.label.volumePercent",
                    backgroundMusicVolumeSlider.getValue()));
        }
    }

    /**
     * Updates the music controls enabled.
     */
    private void updateMusicControlsEnabled()
    {
        if (backgroundMusicVolumeSlider != null && backgroundMusicEnabledBox != null)
        {
            backgroundMusicVolumeSlider.setEnabled(backgroundMusicEnabledBox.isSelected());
        }
    }

    /**
     * Applies the live background music volume.
     */
    private void applyLiveBackgroundMusicVolume()
    {
        if (backgroundMusicEnabledBox != null
                && backgroundMusicEnabledBox.isSelected()
                && backgroundMusicVolumeSlider != null)
        {
            soundManager.setBackgroundMusicVolume(backgroundMusicVolumeSlider.getValue());
        }
    }

    /**
     * Applies the live sound settings.
     */
    private void applyLiveSoundSettings()
    {
        soundManager.configure(
                soundEnabledBox.isSelected(),
                soundEffectsVolumeSlider.getValue(),
                backgroundMusicEnabledBox != null && backgroundMusicEnabledBox.isSelected(),
                backgroundMusicVolumeSlider != null
                        ? backgroundMusicVolumeSlider.getValue()
                        : original.backgroundMusicVolume());
    }

    /**
     * Previews the sound effects volume.
     */
    private void previewSoundEffectsVolume()
    {
        soundManager.previewEffect("remove1", soundEffectsVolumeSlider.getValue());
    }

    /**
     * Restores the sound settings.
     */
    private void restoreSoundSettings()
    {
        soundManager.configure(
                original.soundEnabled(),
                original.soundEffectsVolume(),
                original.backgroundMusicEnabled(),
                original.backgroundMusicVolume());
    }

    /**
     * Handles the cancel action.
     */
    private void handleCancel()
    {
        restoreSoundSettings();
        saved = true;
        dispose();
    }

    /**
     * Updates the randomness label.
     */
    private void updateRandomnessLabel()
    {
        randomnessValueLabel.setText(String.valueOf(randomnessSlider.getValue()));
    }

    /**
     * Creates a fixed width percent label.
     *
     * @return fixed width percent label
     */
    private static JLabel createFixedWidthPercentLabel()
    {
        return createFixedWidthValueLabel("100%");
    }

    /**
     * Creates a fixed width number label.
     *
     * @return fixed width number label
     */
    private static JLabel createFixedWidthNumberLabel()
    {
        return createFixedWidthValueLabel("100");
    }

    /**
     * Creates a fixed width value label.
     *
     * @param template template
     * @return fixed width value label
     */
    private static JLabel createFixedWidthValueLabel(String template)
    {
        JLabel label = new JLabel(template, SwingConstants.TRAILING);
        FontMetrics metrics = label.getFontMetrics(label.getFont());
        int width = metrics.stringWidth(template) + metrics.charWidth('0');
        Dimension size = new Dimension(width, label.getPreferredSize().height);
        label.setPreferredSize(size);
        label.setMinimumSize(size);
        label.setMaximumSize(size);
        return label;
    }

    /**
     * Creates a language combo box that displays native language names.
     *
     * @param selectedCode selected code
     * @return language combo box
     */
    private static JComboBox<String> createLanguageComboBox(String selectedCode)
    {
        Map<String, String> languages = LocaleCatalog.availableLanguages();
        JComboBox<String> box = new JComboBox<>(languages.keySet().toArray(new String[0]));
        box.setRenderer(new DefaultListCellRenderer()
        {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean isSelected,
                                                                   boolean cellHasFocus)
            {
                String code = (String) value;
                String text = code == null ? "" : UiLabels.languageLabel(code);
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });
        box.setSelectedItem(selectedCode);
        return box;
    }

    /**
     * Creates a section constraints.
     *
     * @return section constraints
     */
    private static GridBagConstraints sectionConstraints()
    {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.weightx = 0.3;
        gbc.weighty = 0;
        return gbc;
    }

    /**
     * Clamps a dimension text field to valid custom board bounds on focus loss.
     *
     * @param field field
     */
    private void attachDimensionClamping(JTextField field)
    {
        field.addFocusListener(new FocusAdapter()
        {
            @Override
            public void focusLost(FocusEvent e)
            {
                int clamped = parseDimension(field.getText(), GameSettings.MIN_CUSTOM_DIMENSION);
                field.setText(String.valueOf(clamped));
            }
        });
    }

    /**
     * Enables custom width/height fields only when the Custom preset is selected.
     */
    private void updateSizeFields()
    {
        GameSettings.BoardSizePreset preset = (GameSettings.BoardSizePreset) sizePresetBox.getSelectedItem();
        boolean custom = preset == GameSettings.BoardSizePreset.CUSTOM;
        widthField.setEnabled(custom);
        heightField.setEnabled(custom);
        if (!custom && preset != null)
        {
            widthField.setText(String.valueOf(preset.width()));
            heightField.setText(String.valueOf(preset.height()));
        }
    }

    /**
     * Returns the skin selected in the combo box, falling back to the working copy.
     *
     * @return skin selected in the combo box
     */
    private GameSettings.Skin previewSkin()
    {
        GameSettings.Skin skin = (GameSettings.Skin) skinBox.getSelectedItem();
        return skin == null ? workingCopy.skin() : skin;
    }

    /**
     * Rebuilds clickable block preview panels for the current color count and skin.
     */
    private void refreshBlockPreviews()
    {
        blockPreviews.removeAll();
        int numColors = numColorsValue();
        GameSettings.Skin skin = previewSkin();

        for (int i = 0; i < numColors; i++)
        {
            final int index = i;
            BlockPreviewPanel preview = new BlockPreviewPanel(index, workingColors[index], skin, false);
            preview.setToolTipText(Messages.format("advanced.colorTooltip",
                    GameSettings.letterForColorIndex(index)));
            preview.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            preview.addMouseListener(new MouseAdapter()
            {
                @Override
                public void mouseClicked(MouseEvent e)
                {
                    new ColorPickerDialog((JFrame) getOwner(), workingColors[index], color ->
                    {
                        workingColors[index] = color;
                        refreshBlockPreviews();
                    }).setVisible(true);
                }
            });
            blockPreviews.add(preview);
        }
        blockPreviews.revalidate();
        blockPreviews.repaint();
    }

    /**
     * Validates gameplay changes, copies control values to the working copy, and saves.
     */
    private void handleSave()
    {
        GameSettings.BoardSizePreset preset = (GameSettings.BoardSizePreset) sizePresetBox.getSelectedItem();
        int newWidth = parseDimension(widthField.getText(), workingCopy.boardWidth());
        int newHeight = parseDimension(heightField.getText(), workingCopy.boardHeight());

        // Confirm when gameplay settings change during an active scored game
        boolean gameplayChanged = preset != original.boardSizePreset()
                || newWidth != original.boardWidth()
                || newHeight != original.boardHeight()
                || numColorsValue() != original.numColors()
                || difficultyBox.getSelectedItem() != original.generationDifficulty()
                || randomnessSlider.getValue() != original.randomness()
                || timerEnabledBox.isSelected() != original.timerEnabled()
                || !timerSpinner.getValue().equals(original.timerSeconds());

        if (gameplayChanged && gameHasScore)
        {
            int result = JOptionPane.showConfirmDialog(this,
                    Messages.get("advanced.warning.gameplayChange"),
                    Messages.get("advanced.warning.title"),
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (result != JOptionPane.OK_OPTION)
            {
                return;
            }
        }

        // Apply all settings from controls
        workingCopy.setBoardSizePreset(preset);
        if (preset == GameSettings.BoardSizePreset.CUSTOM)
        {
            workingCopy.setCustomWidth(newWidth);
            workingCopy.setCustomHeight(newHeight);
        }
        workingCopy.setNumColors(numColorsValue());
        workingCopy.setGenerationDifficulty((GameSettings.GenerationDifficulty) difficultyBox.getSelectedItem());
        workingCopy.setRandomness(randomnessSlider.getValue());
        for (int i = 0; i < workingColors.length; i++)
        {
            workingCopy.setColorAt(i, workingColors[i]);
        }
        workingCopy.setTimerEnabled(timerEnabledBox.isSelected());
        workingCopy.setTimerSeconds((Integer) timerSpinner.getValue());
        workingCopy.setAnimationsEnabled(animationsEnabledBox.isSelected());
        workingCopy.setEnable3DAcceleration(false);
        workingCopy.setSkin((GameSettings.Skin) skinBox.getSelectedItem());
        workingCopy.setUiTheme((GameSettings.UiTheme) themeBox.getSelectedItem());
        workingCopy.setBackground((GameSettings.Background) backgroundBox.getSelectedItem());
        workingCopy.setLanguageCode((String) languageBox.getSelectedItem());
        workingCopy.setSoundEnabled(soundEnabledBox.isSelected());
        workingCopy.setSoundEffectsVolume(soundEffectsVolumeSlider.getValue());
        if (backgroundMusicEnabledBox != null)
        {
            workingCopy.setBackgroundMusicEnabled(backgroundMusicEnabledBox.isSelected());
            workingCopy.setBackgroundMusicVolume(backgroundMusicVolumeSlider.getValue());
        }

        saved = true;
        onSave.accept(workingCopy);
        dispose();
    }

    /**
     * Parses and clamps a board dimension string.
     *
     * @param text     user-entered dimension
     * @param fallback value used when parsing fails
     * @return clamped dimension
     */
    private int parseDimension(String text, int fallback)
    {
        try
        {
            int value = Integer.parseInt(text.trim());
            return Math.max(GameSettings.MIN_CUSTOM_DIMENSION,
                    Math.min(GameSettings.MAX_CUSTOM_DIMENSION, value));
        }
        catch (NumberFormatException ex)
        {
            return fallback;
        }
    }
}
