package com.termux.app.terminal;

import android.content.Intent;
import android.net.Uri;

import com.termux.app.TermuxActivity;
import com.termux.app.link.ChromeCustomTabUrlOpener;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowActivity;

@RunWith(RobolectricTestRunner.class)
public class TermuxTerminalViewClientUrlOpensInChromeCustomTabTest {

    private static final String URL_WITHOUT_A_NATIVE_APP_TARGET = "https://example.com/login";

    private static TermuxTerminalViewClient viewClientFor(TermuxActivity activity) {
        return new TermuxTerminalViewClient(activity, null);
    }

    @Test
    public void selectedUrlWithoutANativeAppTargetOpensInAChromeCustomTabForResult() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();

        boolean handled = viewClientFor(activity).onOpenSelectedUrlRequested(URL_WITHOUT_A_NATIVE_APP_TARGET);

        Assert.assertTrue(handled);
        ShadowActivity.IntentForResult started = Shadows.shadowOf(activity).getNextStartedActivityForResult();
        Assert.assertNotNull(started);
        Assert.assertEquals(ChromeCustomTabUrlOpener.REQUEST_CODE_OPEN_URL, started.requestCode);
        Assert.assertEquals(Intent.ACTION_VIEW, started.intent.getAction());
        Assert.assertEquals(Uri.parse(URL_WITHOUT_A_NATIVE_APP_TARGET), started.intent.getData());
    }
}
