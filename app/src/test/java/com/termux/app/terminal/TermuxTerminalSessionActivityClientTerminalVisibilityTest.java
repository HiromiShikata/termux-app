package com.termux.app.terminal;

import android.view.View;
import android.widget.FrameLayout;

import com.termux.app.TermuxActivity;
import com.termux.app.browser.TerminalSessionOverlay;
import com.termux.app.browser.TestOverlayWindowPort;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implements;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowView;

import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(shadows = TermuxTerminalSessionActivityClientTerminalVisibilityTest.RecordingTerminalViewShadow.class)
public class TermuxTerminalSessionActivityClientTerminalVisibilityTest {

    @Test
    public void redrawsCurrentSessionWhenOverlayKeepsTerminalOnScreenWhileActivityIsHidden()
            throws Exception {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class)
            .get();
        RecordingTerminalViewShadow.screenUpdatedCount = 0;
        TerminalView terminalView = new TerminalView(activity, null);
        TerminalSession session = new TerminalSession(null, null, null, null, null, null);
        terminalView.mTermSession = session;
        setField(activity, "mTerminalView", terminalView);
        setField(activity, "mIsVisible", false);

        FrameLayout parent = new FrameLayout(activity);
        parent.addView(terminalView, new FrameLayout.LayoutParams(100, 100));
        View extraKeysView = new View(activity);
        parent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity,
            new TestOverlayWindowPort(), 1000, 100);
        overlay.show(terminalView, null, null, null, terminalView, null, 500);
        setField(activity, "mTerminalSessionOverlay", overlay);

        new TermuxTerminalSessionActivityClient(activity).onTextChanged(session);

        Assert.assertEquals(1, RecordingTerminalViewShadow.screenUpdatedCount);
    }

    @Test
    public void doesNotRedrawCurrentSessionWhenActivityAndOverlayAreBothOffScreen()
            throws Exception {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class)
            .get();
        RecordingTerminalViewShadow.screenUpdatedCount = 0;
        TerminalView terminalView = new TerminalView(activity, null);
        TerminalSession session = new TerminalSession(null, null, null, null, null, null);
        terminalView.mTermSession = session;
        setField(activity, "mTerminalView", terminalView);
        setField(activity, "mIsVisible", false);
        setField(activity, "mTerminalSessionOverlay", null);

        new TermuxTerminalSessionActivityClient(activity).onTextChanged(session);

        Assert.assertEquals(0, RecordingTerminalViewShadow.screenUpdatedCount);
    }

    @Test
    public void redrawsOnlyWhenTerminalIsOnScreenAcrossVisibilityStates() throws Exception {
        Object[][] cases = {{true, false, true}, {false, true, true}, {false, false, false}};
        for (Object[] testCase : cases) {
            TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
            RecordingTerminalViewShadow.screenUpdatedCount = 0;
            TerminalView terminalView = new TerminalView(activity, null);
            TerminalSession session = new TerminalSession(null, null, null, null, null, null);
            terminalView.mTermSession = session;
            setField(activity, "mTerminalView", terminalView);
            setField(activity, "mIsVisible", testCase[0]);
            FrameLayout parent = new FrameLayout(activity);
            parent.addView(terminalView, new FrameLayout.LayoutParams(100, 100));
            if ((Boolean) testCase[1]) {
                TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity,
                    new TestOverlayWindowPort(), 1000, 100);
                overlay.show(terminalView, null, null, null, terminalView, null, 500);
                setField(activity, "mTerminalSessionOverlay", overlay);
            }

            new TermuxTerminalSessionActivityClient(activity).onTextChanged(session);

            Assert.assertEquals((Boolean) testCase[2] ? 1 : 0,
                RecordingTerminalViewShadow.screenUpdatedCount);
        }
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = TermuxActivity.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Implements(TerminalView.class)
    public static final class RecordingTerminalViewShadow extends ShadowView {
        static int screenUpdatedCount;

        public void onScreenUpdated() {
            screenUpdatedCount++;
        }
    }
}
