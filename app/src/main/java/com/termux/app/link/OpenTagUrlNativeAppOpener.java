package com.termux.app.link;

import android.content.Context;

import androidx.annotation.NonNull;

import com.termux.app.browser.OpenTagBrowserController;

public final class OpenTagUrlNativeAppOpener implements OpenTagBrowserController.UrlOpener {

    private final Context mContext;

    private final UrlOpener mUrlOpener;

    public OpenTagUrlNativeAppOpener(@NonNull Context context, @NonNull UrlOpener urlOpener) {
        this.mContext = context;
        this.mUrlOpener = urlOpener;
    }

    @Override
    public void openUrlInTabForSession(@NonNull String sessionHandle, @NonNull String url) {
        NativeAppLink.NativeAppTarget target = NativeAppLink.resolveTarget(url);
        if (target != null) {
            return;
        }
        mUrlOpener.openUrl(url);
    }
}
