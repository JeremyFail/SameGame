package com.failprooftech;

import com.failprooftech.i18n.Messages;
import com.failprooftech.model.GameSettings;
import com.failprooftech.persistence.SettingsPersistence;
import com.failprooftech.ui.AppIcons;
import com.failprooftech.ui.FatalErrorHandler;
import com.failprooftech.ui.MainFrame;
import com.failprooftech.ui.OpenGLGemCapability;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Window;

/**
 * Entry point for the Same Game application.
 * <p>
 * Initializes FlatLaf theming, loads persisted settings, and displays the main window.
 * </p>
 */
public final class SameGame
{

    /** Application display name. */
    public static final String APP_NAME = "Same Game";

    /** Current application version. */
    public static final String VERSION = "1.0.0";

    /**
     * Private constructor - utility/entry class.
     */
    private SameGame()
    {
    }

    /**
     * Application entry point.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args)
    {
        FatalErrorHandler.install();
        configureOpenGLProperties();
        if (OpenGLGemCapability.isFeatureEnabled())
        {
            OpenGLGemCapability.probeAtStartup();
        }
        SwingUtilities.invokeLater(() -> startApplication(false));
    }

    /**
     * Clears persisted settings and attempts to launch again. Invoked from the fatal-error dialog.
     */
    public static void restartWithDefaultSettings()
    {
        SettingsPersistence.clearAll();
        for (Window window : Window.getWindows())
        {
            window.dispose();
        }
        startApplication(true);
    }

    /**
     * Loads settings, applies locale and theme, and shows the main window.
     *
     * @param afterReset {@code true} when invoked after a settings reset
     */
    private static void startApplication(boolean afterReset)
    {
        try
        {
            AppIcons.installTaskbarIcon();
            GameSettings settings = SettingsPersistence.load();
            OpenGLGemCapability.applyToSettings(settings);
            Messages.setLanguage(settings.languageCode());
            applyTheme(settings.uiTheme());
            MainFrame frame = new MainFrame(settings);
            frame.setVisible(true);
        }
        catch (Throwable error)
        {
            FatalErrorHandler.handleStartupFailure(error);
        }
    }
    
    /**
     * Applies the selected FlatLaf UI theme.
     *
     * @param theme the theme to activate
     */
    public static void applyTheme(GameSettings.UiTheme theme)
    {
        try
        {
            switch (theme)
            {
                case FLAT_DARK -> FlatDarkLaf.setup();
                case FLAT_LIGHT -> FlatLightLaf.setup();
            }
            UIManager.put("TitlePane.menuBarEmbedded", false);
        }
        catch (Exception ex)
        {
            System.err.println("Failed to set FlatLaf theme: " + ex.getMessage());
        }
    }

    /** Sets JOGL system properties when 3D acceleration is enabled. */
    private static void configureOpenGLProperties()
    {
        if (!OpenGLGemCapability.isFeatureEnabled())
        {
            return;
        }
        System.setProperty("jogamp.gluegen.UseTempJarCache", "true");
        System.setProperty("jogamp.debug.JNILifecycle", "false");
    }
}
