package com.termux.shared.interact;

import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.text.Layout;
import android.text.Selection;
import android.text.Spannable;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.URLSpan;
import android.view.MotionEvent;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.termux.shared.R;

import java.util.Locale;

public final class TextViewUrlLongPressMenu extends LinkMovementMethod {

    private enum UrlLongPressMenuItem {
        OPEN_IN_CHROME(R.string.action_url_long_press_open_in_chrome),
        COPY_URL(R.string.action_url_long_press_copy_url),
        SHARE_URL(R.string.action_url_long_press_share_url);

        @StringRes
        private final int mLabelResId;

        UrlLongPressMenuItem(@StringRes int labelResId) {
            mLabelResId = labelResId;
        }

        void performOn(@NonNull Context context, @NonNull String url) {
            switch (this) {
                case OPEN_IN_CHROME:
                    ShareUtils.openUrlInChrome(context, url);
                    break;
                case COPY_URL:
                    ShareUtils.copyTextToClipboard(context, url,
                        context.getString(R.string.msg_url_long_press_url_copied_to_clipboard));
                    break;
                case SHARE_URL:
                    ShareUtils.shareText(context, null, url);
                    break;
            }
        }
    }

    private final TextView mTextView;
    private float mDownX;
    private float mDownY;
    private boolean mMenuShownByThisPress;

    private TextViewUrlLongPressMenu(@NonNull TextView textView) {
        mTextView = textView;
    }

    public static void attachTo(@NonNull TextView textView) {
        TextViewUrlLongPressMenu menu = new TextViewUrlLongPressMenu(textView);
        textView.setMovementMethod(menu);
        textView.setOnLongClickListener(view -> menu.showForPressedWebUrl());
    }

    @Override
    public boolean onTouchEvent(TextView widget, Spannable buffer, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mDownX = event.getX();
            mDownY = event.getY();
            mMenuShownByThisPress = false;
        } else if (action == MotionEvent.ACTION_UP && mMenuShownByThisPress) {
            mMenuShownByThisPress = false;
            Selection.removeSelection(buffer);
            return true;
        }
        return super.onTouchEvent(widget, buffer, event);
    }

    private boolean showForPressedWebUrl() {
        String url = webUrlAt(mDownX, mDownY);
        if (url == null) {
            return false;
        }
        mMenuShownByThisPress = true;
        Context context = mTextView.getContext();
        UrlLongPressMenuItem[] items = UrlLongPressMenuItem.values();
        CharSequence[] labels = new CharSequence[items.length];
        for (int index = 0; index < items.length; index++) {
            labels[index] = context.getString(items[index].mLabelResId);
        }
        DialogUtils.showDismissibleOnTouchOutside(new AlertDialog.Builder(context)
            .setTitle(url)
            .setItems(labels, (dialog, which) -> items[which].performOn(context, url)));
        return true;
    }

    @Nullable
    private String webUrlAt(float viewX, float viewY) {
        Layout layout = mTextView.getLayout();
        CharSequence text = mTextView.getText();
        if (layout == null || !(text instanceof Spanned)) {
            return null;
        }
        int x = Math.round(viewX) - mTextView.getTotalPaddingLeft() + mTextView.getScrollX();
        int y = Math.round(viewY) - mTextView.getTotalPaddingTop() + mTextView.getScrollY();
        int line = layout.getLineForVertical(y);
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) {
            return null;
        }
        int offset = layout.getOffsetForHorizontal(line, x);
        for (URLSpan span : ((Spanned) text).getSpans(offset, offset, URLSpan.class)) {
            if (isWebUrl(span.getURL())) {
                return span.getURL();
            }
        }
        return null;
    }

    private static boolean isWebUrl(@Nullable String url) {
        if (url == null) {
            return false;
        }
        String scheme = Uri.parse(url).getScheme();
        if (scheme == null) {
            return false;
        }
        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        return normalizedScheme.equals("http") || normalizedScheme.equals("https");
    }
}
