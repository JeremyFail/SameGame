package com.failprooftech.ui;

import com.failprooftech.SameGame;

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;

import javax.swing.SwingUtilities;

/**
 * Installs global handlers for uncaught startup and runtime errors.
 */
public final class FatalErrorHandler
{

    private static volatile boolean handling;
    private static volatile boolean installed;

    private FatalErrorHandler()
    {
    }

    /**
     * Installs uncaught-exception and EDT dispatch handlers.
     */
    public static void install()
    {
        if (installed)
        {
            return;
        }
        installed = true;

        Thread.setDefaultUncaughtExceptionHandler(FatalErrorHandler::handleUncaught);
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(new GuardedEventQueue());
    }

    /**
     * Shows the startup error dialog and offers retry with default settings.
     *
     * @param error the startup failure
     */
    public static void handleStartupFailure(Throwable error)
    {
        showErrorDialog(error, SameGame::restartWithDefaultSettings);
    }

    /**
     * Routes an uncaught thread exception to the error dialog on the EDT.
     *
     * @param thread thread
     * @param error error
     */
    private static void handleUncaught(Thread thread, Throwable error)
    {
        if (SwingUtilities.isEventDispatchThread())
        {
            showErrorDialog(error, SameGame::restartWithDefaultSettings);
        }
        else
        {
            SwingUtilities.invokeLater(() -> showErrorDialog(error, SameGame::restartWithDefaultSettings));
        }
    }

    /**
     * Shows {@link StartupErrorDialog}, guarding against recursive error handling.
     *
     * @param error error
     * @param onTryAgain on try again
     */
    private static void showErrorDialog(Throwable error, Runnable onTryAgain)
    {
        if (handling)
        {
            error.printStackTrace();
            return;
        }
        handling = true;
        try
        {
            System.err.println("Same Game: fatal error - " + error.getMessage());
            error.printStackTrace();
            StartupErrorDialog.show(error, () ->
            {
                handling = false;
                onTryAgain.run();
            });
        }
        catch (Throwable dialogError)
        {
            handling = false;
            error.printStackTrace();
            dialogError.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Event queue that catches dispatch failures and shows the startup error dialog.
     *
     * @param event event
     */
    private static final class GuardedEventQueue extends EventQueue
    {
        @Override
        protected void dispatchEvent(AWTEvent event)
        {
            try
            {
                super.dispatchEvent(event);
            }
            catch (Throwable error)
            {
                showErrorDialog(error, SameGame::restartWithDefaultSettings);
            }
        }
    }
}
