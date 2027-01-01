package com.termux.view;

import android.view.KeyEvent;
import android.view.MotionEvent;

import com.termux.terminal.TerminalSession;

import org.junit.Assert;
import org.junit.Test;

public class TerminalViewClientUrlTapContractTest {

    @Test
    public void defaultTappedUrlCallbackDelegatesToSelectedUrlCallback() {
        TerminalViewClient client = new MinimalClient();

        Assert.assertTrue(client.onOpenTappedUrlRequested("https://example.com/tapped"));
        Assert.assertEquals("https://example.com/tapped", ((MinimalClient) client).selectedUrl);
    }

    private static final class MinimalClient implements TerminalViewClient {
        String selectedUrl;

        @Override public float onScale(float scale) { return scale; }
        @Override public void onSingleTapUp(MotionEvent event) { }
        @Override public boolean shouldBackButtonBeMappedToEscape() { return false; }
        @Override public boolean shouldEnforceCharBasedInput() { return false; }
        @Override public boolean shouldUseCtrlSpaceWorkaround() { return false; }
        @Override public boolean isTerminalViewSelected() { return false; }
        @Override public void copyModeChanged(boolean copyMode) { }
        @Override public boolean onKeyDown(int keyCode, KeyEvent event, TerminalSession session) { return false; }
        @Override public boolean onKeyUp(int keyCode, KeyEvent event) { return false; }
        @Override public boolean onLongPress(MotionEvent event) { return false; }
        @Override public boolean onOpenSelectedUrlRequested(String url) {
            selectedUrl = url;
            return true;
        }
        @Override public boolean readControlKey() { return false; }
        @Override public boolean readAltKey() { return false; }
        @Override public boolean readShiftKey() { return false; }
        @Override public boolean readFnKey() { return false; }
        @Override public boolean onCodePoint(int codePoint, boolean ctrlDown, TerminalSession session) { return false; }
        @Override public void onEmulatorSet() { }
        @Override public void logError(String tag, String message) { }
        @Override public void logWarn(String tag, String message) { }
        @Override public void logInfo(String tag, String message) { }
        @Override public void logDebug(String tag, String message) { }
        @Override public void logVerbose(String tag, String message) { }
        @Override public void logStackTraceWithMessage(String tag, String message, Exception exception) { }
        @Override public void logStackTrace(String tag, Exception exception) { }
    }
}
