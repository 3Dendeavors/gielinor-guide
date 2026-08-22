package com.gielinorguide;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.junit.Test;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class GuidePanelTest
{
    @Test
    public void conversationOwnsTheOnlyPanelScroller() throws Exception
    {
        AtomicReference<GuidePanel> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> result.set(new GuidePanel(
            question -> { }, () -> { }, destination -> { })));

        GuidePanel panel = result.get();
        assertSame(panel, panel.getWrappedPanel());
        Component center = ((BorderLayout) panel.getLayout())
            .getLayoutComponent(BorderLayout.CENTER);
        assertTrue(center instanceof JScrollPane);
        assertTrue(((JScrollPane) center).isWheelScrollingEnabled());
    }
}
