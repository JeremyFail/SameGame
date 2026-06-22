package com.failprooftech.ui;

import com.failprooftech.SameGame;
import com.failprooftech.i18n.LocaleCatalog;
import com.failprooftech.i18n.Messages;
import com.failprooftech.model.Board;
import com.failprooftech.model.BoardGenerator;
import com.failprooftech.model.GameSession;
import com.failprooftech.model.GameSettings;
import com.failprooftech.model.Scoring;
import com.failprooftech.persistence.SettingsPersistence;
import com.failprooftech.sound.SoundManager;

import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import javax.swing.OverlayLayout;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Primary application window containing the game board, menus, and status bar.
 */
public final class MainFrame extends JFrame
{

    private GameSettings settings;
    private GameSession session;
    private final GameBoardPanel boardPanel = new GameBoardPanel();
    private final LoadingOverlay loadingOverlay = new LoadingOverlay();
    private final StatusBar statusBar = new StatusBar();
    private final SoundManager soundManager = new SoundManager();

    private ObjectivesFrame objectivesFrame;
    private HighScoresFrame highScoresFrame;
    private HelpFrame helpFrame;

    private JMenuItem undoItem;
    private JMenuItem redoItem;
    private JCheckBoxMenuItem soundMenuItem;
    private JCheckBoxMenuItem musicMenuItem;
    private JCheckBoxMenuItem animationsMenuItem;
    private JCheckBoxMenuItem objectivesMenuItem;
    private JCheckBoxMenuItem highScoresMenuItem;
    private ButtonGroup sizeGroup;
    private JRadioButtonMenuItem sizeSmallItem;
    private JRadioButtonMenuItem sizeNormalItem;
    private JRadioButtonMenuItem sizeLargeItem;
    private final Map<GameSettings.Skin, JRadioButtonMenuItem> skinItems = new LinkedHashMap<>();
    private JRadioButtonMenuItem diffEasyItem;
    private JRadioButtonMenuItem diffMediumItem;
    private JRadioButtonMenuItem diffHardItem;
    private final Map<String, JRadioButtonMenuItem> languageItems = new LinkedHashMap<>();

    private Timer gameTimer;
    private int remainingSeconds;

    /**
     * Creates the main window and starts the first game.
     *
     * @param settings persisted game settings
     */
    public MainFrame(GameSettings settings)
    {
        this.settings = settings;
        setTitle(Messages.get("app.name"));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        AppIcons.applyTo(this);

        session = new GameSession(settings);
        configureSound();

        buildLayout();
        wireBoardEvents();
        installKeyboardShortcuts();

        objectivesFrame = new ObjectivesFrame(this);
        highScoresFrame = new HighScoresFrame(this);
        helpFrame = new HelpFrame(this);

        // Add window listeners to the objectives and high scores frames to handle window closing events
        objectivesFrame.addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                objectivesMenuItem.setSelected(false);
            }
        });
        highScoresFrame.addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                highScoresMenuItem.setSelected(false);
            }
        });

        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                persistSessionState();
            }
        });

        // Add a shutdown hook to persist the session state when the application exits
        Runtime.getRuntime().addShutdownHook(new Thread(this::persistSessionState, "SameGame-SettingsSave"));

        updateMenuChecks();
        startNewGame(false);
        pack();
        applySavedWindowBounds();
    }

    /**
     * Restores saved window bounds or applies a default size.
     */
    private void applySavedWindowBounds()
    {
        SettingsPersistence.loadWindowBounds().ifPresentOrElse(
                bounds -> setBounds(bounds.x, bounds.y, bounds.width, bounds.height),
                () ->
                {
                    setSize(720, 520);
                    setLocationRelativeTo(null);
                });
    }

    /**
     * Persists window bounds and game settings on exit.
     */
    private void persistSessionState()
    {
        if (isDisplayable())
        {
            SettingsPersistence.saveWindowBounds(getX(), getY(), getWidth(), getHeight());
        }
        SettingsPersistence.save(settings);
    }

    /**
     * Assembles the board container, loading overlay, and status bar.
     */
    private void buildLayout()
    {
        JPanel boardContainer = new JPanel();
        boardContainer.setLayout(new OverlayLayout(boardContainer));
        boardPanel.setAlignmentX(0.0f);
        boardPanel.setAlignmentY(0.0f);
        loadingOverlay.setAlignmentX(0.0f);
        loadingOverlay.setAlignmentY(0.0f);
        boardContainer.add(boardPanel);
        boardContainer.add(loadingOverlay);
        loadingOverlay.setVisible(false);

        JPanel center = new JPanel(new BorderLayout());
        center.add(boardContainer, BorderLayout.CENTER);
        center.add(statusBar, BorderLayout.SOUTH);
        setJMenuBar(createMenuBar());
        setContentPane(center);
    }

    /**
     * Builds File, Options, View, and Help menus with localized labels.
     * 
     * @return created menu bar
     */
    private JMenuBar createMenuBar()
    {
        JMenuBar bar = new JMenuBar();

        // - - - - - FILE MENU - - - - -
        JMenu file = new JMenu(Messages.get("menu.file"));

        // New game menu item
        JMenuItem newGame = new JMenuItem(Messages.get("menu.file.newGame"));
        newGame.setAccelerator(KeyStroke.getKeyStroke("F2"));
        newGame.addActionListener(e -> startNewGame(true));

        // Restart game menu item
        JMenuItem restart = new JMenuItem(Messages.get("menu.file.restart"));
        restart.addActionListener(e -> restartGame(true));

        // Undo menu item
        undoItem = new JMenuItem(Messages.get("menu.file.undo"));
        undoItem.setAccelerator(KeyStroke.getKeyStroke("control Z"));
        undoItem.addActionListener(e -> undoMove());

        // Redo menu item
        redoItem = new JMenuItem(Messages.get("menu.file.redo"));
        redoItem.setAccelerator(KeyStroke.getKeyStroke("control Y"));
        redoItem.addActionListener(e -> redoMove());

        // Exit menu item
        JMenuItem exit = new JMenuItem(Messages.get("menu.file.exit"));
        exit.addActionListener(e ->
        {
            persistSessionState();
            dispose();
            System.exit(0);
        });

        file.add(newGame);
        file.add(restart);
        file.add(new JSeparator());
        file.add(undoItem);
        file.add(redoItem);
        file.add(new JSeparator());
        file.add(exit);

        // - - - - - OPTIONS MENU - - - - -
        JMenu options = new JMenu(Messages.get("menu.options"));

        // Difficulty sub-menu
        JMenu difficultyMenu = new JMenu(Messages.get("menu.options.difficulty"));
        ButtonGroup diffGroup = new ButtonGroup();
        diffEasyItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.GenerationDifficulty.EASY));
        diffMediumItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.GenerationDifficulty.MEDIUM));
        diffHardItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.GenerationDifficulty.HARD));
        diffEasyItem.addActionListener(e -> changeDifficulty(GameSettings.GenerationDifficulty.EASY));
        diffMediumItem.addActionListener(e -> changeDifficulty(GameSettings.GenerationDifficulty.MEDIUM));
        diffHardItem.addActionListener(e -> changeDifficulty(GameSettings.GenerationDifficulty.HARD));
        diffGroup.add(diffEasyItem);
        diffGroup.add(diffMediumItem);
        diffGroup.add(diffHardItem);
        difficultyMenu.add(diffEasyItem);
        difficultyMenu.add(diffMediumItem);
        difficultyMenu.add(diffHardItem);

        // Size sub-menu
        JMenu sizeMenu = new JMenu(Messages.get("menu.options.size"));
        sizeGroup = new ButtonGroup();
        sizeSmallItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.BoardSizePreset.SMALL));
        sizeNormalItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.BoardSizePreset.NORMAL));
        sizeLargeItem = new JRadioButtonMenuItem(UiLabels.label(GameSettings.BoardSizePreset.LARGE));
        sizeSmallItem.addActionListener(e -> changeSize(GameSettings.BoardSizePreset.SMALL));
        sizeNormalItem.addActionListener(e -> changeSize(GameSettings.BoardSizePreset.NORMAL));
        sizeLargeItem.addActionListener(e -> changeSize(GameSettings.BoardSizePreset.LARGE));
        sizeGroup.add(sizeSmallItem);
        sizeGroup.add(sizeNormalItem);
        sizeGroup.add(sizeLargeItem);
        sizeMenu.add(sizeSmallItem);
        sizeMenu.add(sizeNormalItem);
        sizeMenu.add(sizeLargeItem);
        sizeMenu.add(new JSeparator());
        JMenuItem customSize = new JMenuItem(UiLabels.label(GameSettings.BoardSizePreset.CUSTOM) + "\u2026");
        customSize.addActionListener(e -> openAdvancedOptionsForCustomSize());
        sizeMenu.add(customSize);

        // Sound toggle menu item
        soundMenuItem = new JCheckBoxMenuItem(Messages.get("menu.options.sound"));
        soundMenuItem.addActionListener(e ->
        {
            settings.setSoundEnabled(soundMenuItem.isSelected());
            configureSound();
            SettingsPersistence.save(settings);
        });

        // Background music toggle menu item
        if (SoundManager.isBackgroundMusicAvailable())
        {
            musicMenuItem = new JCheckBoxMenuItem(Messages.get("menu.options.music"));
            musicMenuItem.addActionListener(e ->
            {
                settings.setBackgroundMusicEnabled(musicMenuItem.isSelected());
                configureSound();
                SettingsPersistence.save(settings);
            });
        }

        // Animations toggle menu item
        animationsMenuItem = new JCheckBoxMenuItem(Messages.get("menu.options.animations"));
        animationsMenuItem.addActionListener(e ->
        {
            settings.setAnimationsEnabled(animationsMenuItem.isSelected());
            boardPanel.settingsChanged();
            SettingsPersistence.save(settings);
        });

        // Language sub-menu
        JMenu languageMenu = new JMenu(Messages.get("menu.options.language"));
        ButtonGroup languageGroup = new ButtonGroup();
        languageItems.clear();
        for (Map.Entry<String, String> entry : LocaleCatalog.availableLanguages().entrySet())
        {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(entry.getValue());
            String code = entry.getKey();
            item.addActionListener(e -> changeLanguage(code));
            languageGroup.add(item);
            languageItems.put(code, item);
            languageMenu.add(item);
        }

        // Advanced options menu item
        JMenuItem advanced = new JMenuItem(Messages.get("menu.options.advanced"));
        advanced.addActionListener(e -> openAdvancedOptions());

        options.add(languageMenu);
        options.add(new JSeparator());
        options.add(difficultyMenu);
        options.add(sizeMenu);
        options.add(new JSeparator());
        options.add(soundMenuItem);
        if (musicMenuItem != null)
        {
            options.add(musicMenuItem);
        }
        options.add(animationsMenuItem);
        options.add(new JSeparator());
        options.add(advanced);

        // - - - - - VIEW MENU - - - - -
        JMenu view = new JMenu(Messages.get("menu.view"));

        // Skin sub-menu
        JMenu skinMenu = new JMenu(Messages.get("menu.view.skin"));
        ButtonGroup skinGroup = new ButtonGroup();
        skinItems.clear();
        for (GameSettings.Skin skin : GameSettings.Skin.values())
        {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(UiLabels.label(skin));
            item.addActionListener(e -> changeSkin(skin));
            skinGroup.add(item);
            skinItems.put(skin, item);
            skinMenu.add(item);
        }

        // Objectives toggle menu item
        objectivesMenuItem = new JCheckBoxMenuItem(Messages.get("menu.view.objectives"));
        objectivesMenuItem.addActionListener(e -> toggleObjectives());

        // High scores toggle menu item
        highScoresMenuItem = new JCheckBoxMenuItem(Messages.get("menu.view.highScores"));
        highScoresMenuItem.addActionListener(e -> toggleHighScores());
        
        view.add(skinMenu);
        view.add(new JSeparator());
        view.add(objectivesMenuItem);
        view.add(highScoresMenuItem);

        // - - - - - HELP MENU - - - - -
        JMenu help = new JMenu(Messages.get("menu.help"));

        // Help menu item
        JMenuItem helpItem = new JMenuItem(Messages.get("menu.help.help"));
        helpItem.setAccelerator(KeyStroke.getKeyStroke("F1"));
        helpItem.addActionListener(e -> showHelp());

        // About menu item
        JMenuItem about = new JMenuItem(Messages.get("menu.help.about"));
        about.addActionListener(e -> new AboutDialog(this).setVisible(true));
        
        help.add(helpItem);
        help.add(about);

        bar.add(file);
        bar.add(options);
        bar.add(view);
        bar.add(help);
        return bar;
    }

    /** Registers global keyboard shortcuts for undo, redo, new game, and help. */
    private void installKeyboardShortcuts()
    {
        JComponent root = getRootPane();
        root.registerKeyboardAction(e -> undoMove(),
                KeyStroke.getKeyStroke("control Z"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        root.registerKeyboardAction(e -> redoMove(),
                KeyStroke.getKeyStroke("control Y"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        root.registerKeyboardAction(e -> startNewGame(true),
                KeyStroke.getKeyStroke("F2"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        root.registerKeyboardAction(e -> showHelp(),
                KeyStroke.getKeyStroke("F1"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** Brings the help frame to the front. */
    private void showHelp()
    {
        helpFrame.setVisible(true);
        helpFrame.toFront();
    }

    /** Connects board selection and move confirmation to session and status bar. */
    private void wireBoardEvents()
    {
        boardPanel.setOnSelectionChanged(() ->
        {
            if (session.isLocked())
            {
                showLockedGamePrompt();
                boardPanel.clearHighlight();
                return;
            }
            Board.Group group = boardPanel.highlightedGroup();
            if (group != null)
            {
                statusBar.setSelection(group.size(), Scoring.pointsForGroup(group.size()));
            }
        });
        boardPanel.setOnSelectionCleared(() -> statusBar.clearSelection());
        boardPanel.setOnGroupConfirmed(group ->
        {
            if (session.isLocked())
            {
                showLockedGamePrompt();
                return;
            }
            if (boardPanel.isAnimating())
            {
                return;
            }
            setMoveActionsEnabled(false);
            soundManager.playRemove();
            boardPanel.animateRemove(group, () ->
            {
                session.applyMove(group);
                refreshUI(false);
                setMoveActionsEnabled(true);
                if (!session.isLocked() && !session.board().hasAnyMove())
                {
                    handleGameOver(false);
                }
            });
        });
    }

    /**
     * Enables or disables undo/redo menu items based on session state and animation.
     *
     * @param enabled {@code false} while a move animation is playing
     */
    private void setMoveActionsEnabled(boolean enabled)
    {
        undoItem.setEnabled(enabled && session.canUndo());
        redoItem.setEnabled(enabled && session.canRedo());
    }

    /**
     * Generates a new board on a background thread and starts a fresh session.
     *
     * @param confirmIfNeeded whether to confirm when abandoning a scored game
     */
    private void startNewGame(boolean confirmIfNeeded)
    {
        if (confirmIfNeeded && !confirmAbandonGame(Messages.get("confirm.action.newGame")))
        {
            return;
        }
        stopTimer();
        setEnabled(false);
        loadingOverlay.showOverlay();

        new SwingWorker<BoardGenerator.GeneratedBoard, Void>()
        {
            @Override
            protected BoardGenerator.GeneratedBoard doInBackground()
            {
                return BoardGenerator.generate(settings, System.nanoTime());
            }

            @Override
            protected void done()
            {
                try
                {
                    // Apply generated board on the EDT
                    BoardGenerator.GeneratedBoard generated = get();
                    session = new GameSession(settings);
                    session.newGame(generated.board(), generated.seed());
                    refreshUI(true);
                    startTimerIfEnabled();
                }
                catch (Exception ex)
                {
                    JOptionPane.showMessageDialog(MainFrame.this,
                            Messages.format("error.boardGeneration", ex.getMessage()),
                            Messages.get("error.title"), JOptionPane.ERROR_MESSAGE);
                }
                finally
                {
                    loadingOverlay.hideOverlay();
                    setEnabled(true);
                    focusGameWindow();
                }
            }
        }.execute();
    }

    /** Restores and focuses the main window after background work completes. */
    private void focusGameWindow()
    {
        SwingUtilities.invokeLater(() ->
        {
            setState(NORMAL);
            toFront();
            requestFocus();
        });
    }

    /**
     * Restarts the current board with the same seed.
     *
     * @param confirmIfNeeded whether to confirm when abandoning a scored game
     */
    private void restartGame(boolean confirmIfNeeded)
    {
        if (confirmIfNeeded && !confirmAbandonGame(Messages.get("confirm.action.restart")))
        {
            return;
        }
        stopTimer();
        session.restart();
        refreshUI(false);
        startTimerIfEnabled();
    }

    /** Reverts the last move when undo is available and the board is idle. */
    private void undoMove()
    {
        if (boardPanel.isAnimating())
        {
            return;
        }
        if (session.isLocked())
        {
            showLockedGamePrompt();
            return;
        }
        if (session.undo())
        {
            boardPanel.clearHighlight();
            refreshUI(false);
        }
    }

    /** Re-applies the last undone move when redo is available and the board is idle. */
    private void redoMove()
    {
        if (boardPanel.isAnimating())
        {
            return;
        }
        if (session.isLocked())
        {
            showLockedGamePrompt();
            return;
        }
        if (session.redo())
        {
            boardPanel.clearHighlight();
            refreshUI(false);
        }
    }

    /**
     * Refreshes UI state without resizing the window unless the board dimensions changed.
     *
     * @param boardDimensionsChanged whether to adjust minimum window size for a new board
     */
    private void refreshUI(boolean boardDimensionsChanged)
    {
        boardPanel.configure(session.board(), settings);
        statusBar.setScore(session.score());
        statusBar.clearSelection();
        setMoveActionsEnabled(!boardPanel.isAnimating());
        if (objectivesFrame.isVisible())
        {
            objectivesFrame.update(session.board(), settings);
        }
        if (boardDimensionsChanged)
        {
            applyMinimumSizeForBoard();
        }
        boardPanel.repaint();
    }

    /** Ensures the window is large enough to display the current board dimensions. */
    private void applyMinimumSizeForBoard()
    {
        int minW = Math.max(480, session.board().width() * 16 + 40);
        int minH = Math.max(360, session.board().height() * 16 + 100);
        setMinimumSize(new java.awt.Dimension(minW, minH));
        if (getWidth() < minW || getHeight() < minH)
        {
            setSize(Math.max(getWidth(), minW), Math.max(getHeight(), minH));
        }
    }

    /**
     * Applies a board size preset and starts a new game.
     *
     * @param preset selected size preset
     */
    private void changeSize(GameSettings.BoardSizePreset preset)
    {
        if (preset == settings.boardSizePreset())
        {
            updateMenuChecks();
            return;
        }
        if (!confirmSettingsChange(Messages.get("confirm.action.changeSize")))
        {
            updateMenuChecks();
            return;
        }
        settings.setBoardSizePreset(preset);
        SettingsPersistence.save(settings);
        updateMenuChecks();
        startNewGame(false);
    }

    /**
     * Applies a tile skin and refreshes the board display.
     *
     * @param skin selected skin
     */
    private void changeSkin(GameSettings.Skin skin)
    {
        if (skin == settings.skin())
        {
            updateMenuChecks();
            return;
        }
        settings.setSkin(skin);
        configureSound();
        SettingsPersistence.save(settings);
        updateMenuChecks();
        refreshUI(false);
    }

    /**
     * Applies a generation difficulty and starts a new game.
     *
     * @param difficulty selected difficulty
     */
    private void changeDifficulty(GameSettings.GenerationDifficulty difficulty)
    {
        if (difficulty == settings.generationDifficulty())
        {
            updateMenuChecks();
            return;
        }
        if (!confirmSettingsChange(Messages.get("confirm.action.changeDifficulty")))
        {
            updateMenuChecks();
            return;
        }
        settings.setGenerationDifficulty(difficulty);
        SettingsPersistence.save(settings);
        updateMenuChecks();
        startNewGame(false);
    }

    /** Shows or hides the objectives frame based on the View menu checkbox. */
    private void toggleObjectives()
    {
        if (objectivesMenuItem.isSelected())
        {
            objectivesFrame.update(session.board(), settings);
            objectivesFrame.showPinned();
        }
        else
        {
            objectivesFrame.setVisible(false);
        }
    }

    /** Shows or hides the high scores frame based on the View menu checkbox. */
    private void toggleHighScores()
    {
        if (highScoresMenuItem.isSelected())
        {
            highScoresFrame.refresh();
            highScoresFrame.setLocation(getX() + getWidth() + 8, getY());
            highScoresFrame.setVisible(true);
            highScoresFrame.toFront();
        }
        else
        {
            highScoresFrame.setVisible(false);
        }
    }

    /** Synchronizes menu radio and checkbox states with current settings and frame visibility. */
    private void updateMenuChecks()
    {
        if (settings.boardSizePreset() == GameSettings.BoardSizePreset.CUSTOM)
        {
            sizeGroup.clearSelection();
        }
        else
        {
            sizeSmallItem.setSelected(settings.boardSizePreset() == GameSettings.BoardSizePreset.SMALL);
            sizeNormalItem.setSelected(settings.boardSizePreset() == GameSettings.BoardSizePreset.NORMAL);
            sizeLargeItem.setSelected(settings.boardSizePreset() == GameSettings.BoardSizePreset.LARGE);
        }
        for (Map.Entry<GameSettings.Skin, JRadioButtonMenuItem> entry : skinItems.entrySet())
        {
            entry.getValue().setSelected(entry.getKey() == settings.skin());
        }
        diffEasyItem.setSelected(settings.generationDifficulty() == GameSettings.GenerationDifficulty.EASY);
        diffMediumItem.setSelected(settings.generationDifficulty() == GameSettings.GenerationDifficulty.MEDIUM);
        diffHardItem.setSelected(settings.generationDifficulty() == GameSettings.GenerationDifficulty.HARD);
        soundMenuItem.setSelected(settings.soundEnabled());
        if (musicMenuItem != null)
        {
            musicMenuItem.setSelected(settings.backgroundMusicEnabled());
        }
        animationsMenuItem.setSelected(settings.animationsEnabled());
        JRadioButtonMenuItem languageItem = languageItems.get(settings.languageCode());
        if (languageItem != null)
        {
            languageItem.setSelected(true);
        }
        objectivesMenuItem.setSelected(objectivesFrame.isVisible());
        highScoresMenuItem.setSelected(highScoresFrame.isVisible());
    }

    /** Opens the advanced options dialog on the default tab. */
    private void openAdvancedOptions()
    {
        openAdvancedOptions(0, false);
    }

    /** Opens advanced options on the Gameplay tab with custom size controls focused. */
    private void openAdvancedOptionsForCustomSize()
    {
        openAdvancedOptions(AdvancedOptionsDialog.TAB_GAMEPLAY, true);
    }

    /**
     * Opens the advanced options dialog and applies saved changes.
     *
     * @param initialTab       tab index to select on open
     * @param focusCustomSize  whether to highlight custom board size controls
     */
    private void openAdvancedOptions(int initialTab, boolean focusCustomSize)
    {
        AdvancedOptionsDialog dialog = new AdvancedOptionsDialog(this, settings, session.hasScore(), soundManager, saved ->
        {
            GameSettings.UiTheme oldTheme = settings.uiTheme();
            String oldLanguage = settings.languageCode();
            boolean difficultyChanged = saved.boardWidth() != settings.boardWidth()
                    || saved.boardHeight() != settings.boardHeight()
                    || saved.numColors() != settings.numColors()
                    || saved.boardSizePreset() != settings.boardSizePreset()
                    || saved.generationDifficulty() != settings.generationDifficulty()
                    || saved.randomness() != settings.randomness()
                    || saved.timerEnabled() != settings.timerEnabled()
                    || saved.timerSeconds() != settings.timerSeconds();

            settings = saved;
            configureSound();
            SettingsPersistence.save(settings);

            // Locale change rebuilds all menus and child frames
            if (!saved.languageCode().equals(oldLanguage))
            {
                Messages.setLanguage(saved.languageCode());
                applyLocale();
            }
            else
            {
                updateMenuChecks();
            }

            if (!saved.uiTheme().equals(oldTheme))
            {
                SameGame.applyTheme(saved.uiTheme());
                SwingUtilities.updateComponentTreeUI(this);
                SwingUtilities.updateComponentTreeUI(objectivesFrame);
                SwingUtilities.updateComponentTreeUI(highScoresFrame);
                SwingUtilities.updateComponentTreeUI(helpFrame);
            }

            if (difficultyChanged)
            {
                session = new GameSession(settings);
                startNewGame(false);
                focusGameWindow();
            }
            else
            {
                session.applySettings(settings);
                refreshUI(false);
                startTimerIfEnabled();
            }
        }, initialTab);
        if (focusCustomSize)
        {
            dialog.focusCustomBoardSize();
        }
        dialog.setVisible(true);
    }

    /**
     * Switches the active language and rebuilds localized UI.
     *
     * @param code language code such as {@code en}
     */
    private void changeLanguage(String code)
    {
        if (code.equals(settings.languageCode()))
        {
            updateMenuChecks();
            return;
        }
        settings.setLanguageCode(code);
        Messages.setLanguage(code);
        SettingsPersistence.save(settings);
        applyLocale();
    }

    /** Rebuilds menus and child frames after a language change. */
    private void applyLocale()
    {
        setTitle(Messages.get("app.name"));
        setJMenuBar(createMenuBar());
        statusBar.applyLocale();
        statusBar.setScore(session.score());
        objectivesFrame.applyLocale();
        highScoresFrame.applyLocale();
        helpFrame.applyLocale();
        updateMenuChecks();
        if (objectivesFrame.isVisible())
        {
            objectivesFrame.update(session.board(), settings);
        }
    }

    /**
     * Asks the user to confirm abandoning a game with a positive score.
     *
     * @param actionDescription localized description of the action being confirmed
     * @return {@code true} if the action may proceed
     */
    private boolean confirmAbandonGame(String actionDescription)
    {
        if (session.score() <= 0)
        {
            return true;
        }
        return JOptionPane.showConfirmDialog(this,
                Messages.format("confirm.abandon", actionDescription),
                Messages.get("confirm.title"), JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /**
     * Asks the user to confirm a settings change that will start a new game.
     *
     * @param changeDescription localized description of the change being confirmed
     * @return {@code true} if the change may proceed
     */
    private boolean confirmSettingsChange(String changeDescription)
    {
        if (session.score() <= 0)
        {
            return true;
        }
        return JOptionPane.showConfirmDialog(this,
                Messages.format("confirm.settingsChange", changeDescription),
                Messages.get("confirm.warning.title"), JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /**
     * Shows the game-over dialog and handles the player's next action.
     *
     * @param fromTimer {@code true} when game over was triggered by the countdown timer
     */
    private void handleGameOver(boolean fromTimer)
    {
        stopTimer();
        statusBar.setTimerText("");
        soundManager.playGameOver();
        boolean[] scoreSaved = {false};
        GameOverDialog dialog = new GameOverDialog(this, session.score(),
                settings.boardWidth(), settings.boardHeight(), settings.numColors(),
                choice ->
                {
                    if (scoreSaved[0])
                    {
                        highScoresFrame.refresh();
                        if (!highScoresFrame.isVisible())
                        {
                            highScoresMenuItem.setSelected(true);
                            toggleHighScores();
                        }
                    }
                    switch (choice)
                    {
                        case NEW_GAME -> startNewGame(false);
                        case PLAY_AGAIN -> restartGame(false);
                        case CLOSE ->
                        {
                            if (fromTimer)
                            {
                                session.lock();
                            }
                        }
                    }
                });
        dialog.setScoreSavedListener(() -> scoreSaved[0] = true);
        dialog.setVisible(true);
    }

    /** Prompts the user to restart or start a new game after a locked (timed-out) session. */
    private void showLockedGamePrompt()
    {
        int choice = JOptionPane.showOptionDialog(this,
                Messages.get("gameOver.locked.message"),
                Messages.get("gameOver.locked.title"),
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                new Object[]{
                        Messages.get("gameOver.locked.playAgain"),
                        Messages.get("gameOver.locked.newGame")
                },
                Messages.get("gameOver.locked.playAgain"));
        if (choice == 0)
        {
            restartGame(false);
        }
        else if (choice == 1)
        {
            startNewGame(false);
        }
    }

    /** Applies sound settings to the sound manager. */
    private void configureSound()
    {
        soundManager.configure(
                settings.soundEnabled(),
                settings.soundEffectsVolume(),
                settings.backgroundMusicEnabled(),
                settings.backgroundMusicVolume());
    }

    /** Starts or resumes the countdown timer when enabled in settings. */
    private void startTimerIfEnabled()
    {
        statusBar.enableTimerDisplay();
        if (!settings.timerEnabled())
        {
            statusBar.setTimerText("");
            return;
        }
        remainingSeconds = settings.timerSeconds();
        updateTimerLabel();
        if (gameTimer == null)
        {
            gameTimer = new Timer(1000, e -> tickTimer());
        }
        gameTimer.start();
    }

    /** Stops the countdown timer if running. */
    private void stopTimer()
    {
        if (gameTimer != null)
        {
            gameTimer.stop();
        }
    }

    /** Updates the status bar with the current remaining time. */
    private void updateTimerLabel()
    {
        int minutes = remainingSeconds / 60;
        int seconds = remainingSeconds % 60;
        statusBar.setTimerText(Messages.format("status.time", minutes, seconds));
    }

    /** Decrements the countdown and triggers game over when time expires. */
    private void tickTimer()
    {
        remainingSeconds--;
        updateTimerLabel();
        if (remainingSeconds <= 0)
        {
            stopTimer();
            handleGameOver(true);
        }
    }
}
