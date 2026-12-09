package com.termux.app.ownercall;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.termux.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowApplication;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class OwnerCallDialogUrlLongPressTest {

    private static final String CHROME_PACKAGE = "com.android.chrome";
    private static final String LEADING_URL = "https://example.com/leading/page";
    private static final String TABLE_URL = "https://example.com/table/page";
    private static final String TRAILING_URL = "https://example.org/trailing?topic=setup";
    private static final String COPYABLE_TEXT = "example-command";
    private static final String BODY = "Open " + LEADING_URL + " first.\n\n"
        + "| Step | Target |\n|---|---|\n| 1 | " + TABLE_URL + " |\n\n"
        + "Then read " + TRAILING_URL + " and run <copy>" + COPYABLE_TEXT + "</copy> today.";
    private static final String[] URL_MENU_ITEMS = {"Open in Chrome", "Copy URL", "Share URL"};
    private static final String[] URLS = {LEADING_URL, TABLE_URL, TRAILING_URL};
    private static final long CALLED_AT_EPOCH_MILLIS = 1786681348000L;
    private static final long NOW = CALLED_AT_EPOCH_MILLIS + 6 * 60 * 1000L;
    private static final int SCREEN_WIDTH_PIXELS = 1080;
    private static final int SCREEN_HEIGHT_PIXELS = 2400;
    private static final OwnerCallDialogGeometry PORTRAIT_GEOMETRY =
        OwnerCallDialogGeometry.resolve(SCREEN_HEIGHT_PIXELS, 0, SCREEN_WIDTH_PIXELS, 120, 36);

    private static final class RecordedActions
        implements OwnerCallDialogBinder.OwnerCallDialogActions {

        private final List<String> tappedUrls = new ArrayList<>();
        private final List<String> copiedTexts = new ArrayList<>();

        @Override
        public void onPreviousCallRequested() {
        }

        @Override
        public void onNextCallRequested() {
        }

        @Override
        public void onDialogCloseRequested() {
        }

        @Override
        public void onCopyableTextTapped(String text) {
            copiedTexts.add(text);
        }

        @Override
        public void onUrlTapped(String url) {
            tappedUrls.add(url);
        }
    }

    private Activity activity;
    private View root;
    private RecordedActions actions;
    private ShadowApplication shadowApplication;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        Context themed = new ContextThemeWrapper(activity,
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        root = LayoutInflater.from(themed)
            .inflate(R.layout.activity_termux, new FrameLayout(themed), false);
        activity.setContentView(root, new ViewGroup.LayoutParams(SCREEN_WIDTH_PIXELS,
            SCREEN_HEIGHT_PIXELS));
        actions = new RecordedActions();
        OwnerCallDialogBinder.bind(root, Collections.singletonList(
                new OwnerCall("https_//example_com/session", "2026-08-14T04:22:28Z", BODY)),
            0, NOW, PORTRAIT_GEOMETRY, actions);
        root.measure(View.MeasureSpec.makeMeasureSpec(SCREEN_WIDTH_PIXELS,
                View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(SCREEN_HEIGHT_PIXELS, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, SCREEN_WIDTH_PIXELS, SCREEN_HEIGHT_PIXELS);
        idleMainLooper();
        ShadowAlertDialog.reset();
        shadowApplication = Shadows.shadowOf((Application) RuntimeEnvironment.getApplication());
        shadowApplication.clearNextStartedActivities();
    }

    @Test
    public void tappingEachUrlStillOpensItThroughOnUrlTapped() {
        for (String url : URLS) {
            actions.tappedUrls.clear();

            tap(textViewShowing(url), url);

            Assert.assertEquals(url, Collections.singletonList(url), actions.tappedUrls);
            Assert.assertNull(url, ShadowAlertDialog.getLatestAlertDialog());
        }
    }

    @Test
    public void tappingTheCopyMarkerStillCopiesItsContent() {
        tap(textViewShowing(COPYABLE_TEXT), COPYABLE_TEXT);

        Assert.assertEquals(Collections.singletonList(COPYABLE_TEXT), actions.copiedTexts);
        Assert.assertTrue(actions.tappedUrls.isEmpty());
    }

    @Test
    public void longPressingEachUrlShowsTheUrlMenuWithoutOpeningTheUrl() {
        for (String url : URLS) {
            ShadowAlertDialog.reset();

            longPress(textViewShowing(url), url);

            AlertDialog menu = ShadowAlertDialog.getLatestAlertDialog();
            Assert.assertNotNull(url, menu);
            Assert.assertTrue(url, menu.isShowing());
            Assert.assertArrayEquals(url, URL_MENU_ITEMS, itemsOf(menu));
            Assert.assertTrue(url, actions.tappedUrls.isEmpty());
        }
    }

    @Test
    public void longPressingAUrlDoesNotOpenItThroughOnUrlTapped() {
        for (String url : URLS) {
            longPress(textViewShowing(url), url);

            Assert.assertEquals(url, Collections.emptyList(), actions.tappedUrls);
        }
    }

    @Test
    public void openInChromeStartsAViewIntentForTheLongPressedUrlInChrome() {
        AlertDialog menu = urlMenuAfterLongPressing(TRAILING_URL);

        Shadows.shadowOf(menu).clickOnItem(0);
        idleMainLooper();

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Assert.assertEquals(Intent.ACTION_VIEW, started.getAction());
        Assert.assertEquals(Uri.parse(TRAILING_URL), started.getData());
        Assert.assertEquals(CHROME_PACKAGE, started.getPackage());
        Assert.assertTrue(actions.tappedUrls.isEmpty());
    }

    @Test
    public void copyUrlPutsTheLongPressedUrlOnTheClipboard() {
        AlertDialog menu = urlMenuAfterLongPressing(TABLE_URL);

        Shadows.shadowOf(menu).clickOnItem(1);
        idleMainLooper();

        ClipboardManager clipboard = (ClipboardManager) activity
            .getSystemService(Context.CLIPBOARD_SERVICE);
        Assert.assertNotNull(clipboard.getPrimaryClip());
        Assert.assertEquals(TABLE_URL,
            clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        Assert.assertTrue(actions.copiedTexts.isEmpty());
    }

    @Test
    public void shareUrlStartsAShareOfTheLongPressedUrl() {
        AlertDialog menu = urlMenuAfterLongPressing(LEADING_URL);

        Shadows.shadowOf(menu).clickOnItem(2);
        idleMainLooper();

        Intent started = shadowApplication.getNextStartedActivity();
        Assert.assertNotNull(started);
        Intent share = Intent.ACTION_CHOOSER.equals(started.getAction())
            ? started.getParcelableExtra(Intent.EXTRA_INTENT) : started;
        Assert.assertNotNull(share);
        Assert.assertEquals(Intent.ACTION_SEND, share.getAction());
        Assert.assertEquals("text/plain", share.getType());
        Assert.assertEquals(LEADING_URL, share.getStringExtra(Intent.EXTRA_TEXT));
    }

    @Test
    public void longPressingPlainTextShowsNoUrlMenu() {
        String[] plainTexts = {"first", "Then read", "Step"};
        for (String plainText : plainTexts) {
            longPress(textViewShowing(plainText), plainText);

            Assert.assertNull(plainText, ShadowAlertDialog.getLatestAlertDialog());
            Assert.assertTrue(plainText, actions.tappedUrls.isEmpty());
        }
    }

    @Test
    public void longPressingTheCopyMarkerShowsNoUrlMenuAndStillCopies() {
        longPress(textViewShowing(COPYABLE_TEXT), COPYABLE_TEXT);

        Assert.assertNull(ShadowAlertDialog.getLatestAlertDialog());
        Assert.assertEquals(Collections.singletonList(COPYABLE_TEXT), actions.copiedTexts);
    }

    private AlertDialog urlMenuAfterLongPressing(String url) {
        longPress(textViewShowing(url), url);
        AlertDialog menu = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull("long-pressing " + url + " shows no URL menu", menu);
        return menu;
    }

    private TextView textViewShowing(String text) {
        TextView found = textViewShowing(root.findViewById(R.id.owner_call_dialog), text);
        Assert.assertNotNull("no text view shows " + text, found);
        Assert.assertNotNull(found.getLayout());
        return found;
    }

    private static TextView textViewShowing(View view, String text) {
        if (view instanceof TextView && view.getVisibility() == View.VISIBLE
            && ((TextView) view).getText().toString().contains(text)) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                TextView found = textViewShowing(group.getChildAt(index), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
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

    private static float[] pointOf(TextView view, String text) {
        int offset = view.getText().toString().indexOf(text) + 2;
        Layout layout = view.getLayout();
        int line = layout.getLineForOffset(offset);
        float x = layout.getPrimaryHorizontal(offset) + view.getTotalPaddingLeft() + 1f;
        float y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
            + view.getTotalPaddingTop();
        return new float[]{x, y};
    }

    private static void tap(TextView view, String text) {
        float[] point = pointOf(view, text);
        long downTime = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN,
            point[0], point[1], 0));
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP, point[0], point[1], 0));
        idleMainLooper();
    }

    private static void longPress(TextView view, String text) {
        float[] point = pointOf(view, text);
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
