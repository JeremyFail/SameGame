package com.failprooftech.ui;

import javax.swing.JFrame;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * A frame that stays pinned beside its owner window.
 */
public class PinnedFrame extends JFrame
{

    private static final int GAP = 8;

    private final JFrame owner;
    private boolean userMoved;

    /**
     * Creates a pinned frame that tracks the owner's position.
     *
     * @param owner owner frame to pin beside
     * @param title window title
     */
    public PinnedFrame(JFrame owner, String title)
    {
        super(title);
        this.owner = owner;
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        AppIcons.applyTo(this);

        owner.addComponentListener(new ComponentAdapter()
        {
            @Override
            public void componentMoved(ComponentEvent e)
            {
                if (!userMoved || isVisible())
                {
                    snapToOwner();
                }
            }

            @Override
            public void componentResized(ComponentEvent e)
            {
                if (isVisible())
                {
                    snapToOwner();
                }
            }
        });

        addComponentListener(new ComponentAdapter()
        {
            @Override
            public void componentMoved(ComponentEvent e)
            {
                userMoved = true;
            }
        });

        owner.addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowIconified(WindowEvent e)
            {
                setVisible(false);
            }
        });
    }

    /**
     * Returns the main window this frame is pinned to.
     *
     * @return owner frame
     */
    protected JFrame pinOwner()
    {
        return owner;
    }

    /**
     * Shows the frame snapped to the owner's right edge.
     */
    public void showPinned()
    {
        userMoved = false;
        snapToOwner();
        setVisible(true);
        toFront();
    }

    /**
     * Moves this frame to the right of the owner with a small gap.
     */
    public void snapToOwner()
    {
        if (owner == null)
        {
            return;
        }
        int x = owner.getX() + owner.getWidth() + GAP;
        int y = owner.getY();
        setLocation(x, y);
    }

    /**
     * Resets manual move tracking so the frame follows the owner again.
     */
    public void resetPin()
    {
        userMoved = false;
    }
}
