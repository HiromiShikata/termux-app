package com.termux.shared.interact;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.URLSpan;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;

import com.termux.shared.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowApplication;

import java.time.Duration;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.R)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MessageDialogUtilsUrlLongPressTest {

    private static final String CHROME_PACKAGE = "com.android.chrome";
    private static final String URL = "https://example.com/docs/page";
    private static final String EMAIL = "someone@example.com";
    private static final String MESSAGE = "Read " + URL + " before you continue with the setup, "
        + "or write to " + EMAIL + " for help.";
    private static final String[] URL_MENU_ITEMS = {"Open in Chrome", "Copy URL", "Share URL"};

    private Activity activity;
    private ShadowApplication shadowApplication;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        shadowApplication = Shadows.shadowOf((Application) RuntimeEnvironment.getApplication());
        shadowApplication.clearNextStartedActivities();
    }

    @Test
    public void theMessageRendersTheUrlAsALink() {
        TextView message = showMessageDialog();

        URLSpan[] spans = ((Spanned) message.getText()).getSpans(0, message.getText().length(),
            URLSpan.class);

        Assert.assertTrue(Arrays.stream(spans).anyMatch(span -> URL.equals(span.getURL())));
    }

    @Test
    public void tappingTheUrlOpensItAsBefore() {
        TextView message = showMessageDialog();
        AlertDialog messageDialog = ShadowAlertDialog.getLatestAlertDialog();

        tap(message, MESSAGE.indexOf(URL) + 3);

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Assert.assertEquals(Intent.ACTION_VIEW, started.getAction());
        Assert.assertEquals(Uri.parse(URL), started.getData());
        Assert.assertSame(messageDialog, ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void longPressingTheUrlShowsTheUrlMenu() {
        TextView message = showMessageDialog();
        AlertDialog messageDialog = ShadowAlertDialog.getLatestAlertDialog();

        longPress(message, MESSAGE.indexOf(URL) + 3);

        AlertDialog menu = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotSame(messageDialog, menu);
        Assert.assertTrue(menu.isShowing());
        Assert.assertArrayEquals(URL_MENU_ITEMS, itemsOf(menu));
        Assert.assertNull(shadowApplication.getNextStartedActivity());
    }

    @Test
    public void openInChromeStartsAViewIntentForTheUrlInChrome() {
        TextView message = showMessageDialog();
        AlertDialog menu = urlMenuAfterLongPressing(message);

        Shadows.shadowOf(menu).clickOnItem(0);
        idleMainLooper();

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Assert.assertEquals(Intent.ACTION_VIEW, started.getAction());
        Assert.assertEquals(Uri.parse(URL), started.getData());
        Assert.assertEquals(CHROME_PACKAGE, started.getPackage());
    }

    @Test
    public void openInChromeFallsBackToTheDefaultBrowserWhenChromeIsMissing() {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(URL));
        ResolveInfo browser = new ResolveInfo();
        browser.activityInfo = new ActivityInfo();
        browser.activityInfo.packageName = "org.example.browser";
        browser.activityInfo.name = "org.example.browser.BrowserActivity";
        Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager())
            .addResolveInfoForIntent(browserIntent, browser);
        shadowApplication.checkActivities(true);
        TextView message = showMessageDialog();
        AlertDialog menu = urlMenuAfterLongPressing(message);

        Shadows.shadowOf(menu).clickOnItem(0);
        idleMainLooper();

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Assert.assertEquals(Intent.ACTION_VIEW, started.getAction());
        Assert.assertEquals(Uri.parse(URL), started.getData());
        Assert.assertNull(started.getPackage());
    }

    @Test
    public void copyUrlPutsTheUrlOnTheClipboard() {
        TextView message = showMessageDialog();
        AlertDialog menu = urlMenuAfterLongPressing(message);

        Shadows.shadowOf(menu).clickOnItem(1);
        idleMainLooper();

        ClipboardManager clipboard = (ClipboardManager) activity
            .getSystemService(Context.CLIPBOARD_SERVICE);
        Assert.assertNotNull(clipboard.getPrimaryClip());
        Assert.assertEquals(URL, clipboard.getPrimaryClip().getItemAt(0).getText().toString());
    }

    @Test
    public void shareUrlStartsAShareOfTheUrl() {
        TextView message = showMessageDialog();
        AlertDialog menu = urlMenuAfterLongPressing(message);

        Shadows.shadowOf(menu).clickOnItem(2);
        idleMainLooper();

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Intent share = Intent.ACTION_CHOOSER.equals(started.getAction())
            ? started.getParcelableExtra(Intent.EXTRA_INTENT) : started;
        Assert.assertNotNull(share);
        Assert.assertEquals(Intent.ACTION_SEND, share.getAction());
        Assert.assertEquals("text/plain", share.getType());
        Assert.assertEquals(URL, share.getStringExtra(Intent.EXTRA_TEXT));
    }

    @Test
    public void longPressingTextThatIsNotAWebUrlShowsNoUrlMenu() {
        int[] offsets = {MESSAGE.indexOf("continue") + 2, MESSAGE.indexOf(EMAIL) + 3};
        for (int offset : offsets) {
            ShadowAlertDialog.reset();
            TextView message = showMessageDialog();
            AlertDialog messageDialog = ShadowAlertDialog.getLatestAlertDialog();

            longPress(message, offset);

            Assert.assertSame("offset " + offset, messageDialog,
                ShadowAlertDialog.getLatestAlertDialog());
        }
    }

    private TextView showMessageDialog() {
        MessageDialogUtils.showMessage(activity, "Setup", MESSAGE, null);
        idleMainLooper();
        AlertDialog messageDialog = ShadowAlertDialog.getLatestAlertDialog();
        TextView message = messageDialog.findViewById(R.id.dialog_message);
        Assert.assertNotNull(message.getLayout());
        return message;
    }

    private static AlertDialog urlMenuAfterLongPressing(TextView message) {
        AlertDialog messageDialog = ShadowAlertDialog.getLatestAlertDialog();
        longPress(message, MESSAGE.indexOf(URL) + 3);
        AlertDialog menu = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotSame("long-pressing the URL shows no URL menu", messageDialog, menu);
        return menu;
    }

    private static String[] itemsOf(AlertDialog menu) {
        CharSequence[] items = Shadows.shadowOf(menu).getItems();
        Assert.assertNotNull(items);
        String[] labels = new String[items.length];
        for (int index = 0; index < items.length; index++) {
            labels[index] = items[index].toString();
        }
        return labels;
    }

    private static float[] pointOf(TextView view, int offset) {
        Layout layout = view.getLayout();
        int line = layout.getLineForOffset(offset);
        float x = layout.getPrimaryHorizontal(offset) + view.getTotalPaddingLeft() + 1f;
        float y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
            + view.getTotalPaddingTop();
        return new float[]{x, y};
    }

    private static void tap(TextView view, int offset) {
        float[] point = pointOf(view, offset);
        long downTime = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN,
            point[0], point[1], 0));
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP, point[0], point[1], 0));
        idleMainLooper();
    }

    private static void longPress(TextView view, int offset) {
        float[] point = pointOf(view, offset);
        long downTime = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN,
            point[0], point[1], 0));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(
            ViewConfiguration.getTapTimeout() + ViewConfiguration.getLongPressTimeout() + 100L));
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP, point[0], point[1], 0));
        idleMainLooper();
    }

    private static void idleMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
}
