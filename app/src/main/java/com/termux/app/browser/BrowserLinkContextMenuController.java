package com.termux.app.browser;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.app.link.NativeAppLink;
import com.termux.shared.interact.DialogUtils;
import com.termux.shared.interact.ShareUtils;
import com.termux.app.settingslink.SettingsLinkEntryPoint;
import com.termux.app.settingslink.SettingsLinkEntryDecision;
import com.termux.app.settingslink.SettingsLinkEntryPolicy;
import com.termux.app.settingslink.SettingsLinkRouter;

import java.util.ArrayList;
import java.util.List;

public final class BrowserLinkContextMenuController {

    public interface Actions {
        void openLinkInBrowser(@NonNull String linkUrl);

        void openLinkInBrowserBackground(@NonNull String linkUrl);

        void createSessionForLink(@NonNull String linkUrl);
    }

    private final Context mContext;

    private final WebView mWebView;

    private final Actions mActions;
    private final SettingsLinkRouter mSettingsLinkRouter;

    private final BrowserWebViewCallbackGuard mCallbackGuard =
        new BrowserWebViewCallbackGuard("BrowserLinkContextMenuController");

    public BrowserLinkContextMenuController(@NonNull Context context, @NonNull WebView webView,
                                            @NonNull Actions actions) {
        this(context, webView, actions, null);
    }

    public BrowserLinkContextMenuController(@NonNull Context context, @NonNull WebView webView,
                                            @NonNull Actions actions,
                                            @Nullable SettingsLinkRouter settingsLinkRouter) {
        this.mContext = context;
        this.mWebView = webView;
        this.mActions = actions;
        this.mSettingsLinkRouter = settingsLinkRouter;
    }

    @SuppressLint("ClickableViewAccessibility")
    public void attach() {
        mWebView.setOnLongClickListener(view -> onWebViewLongPress());
    }

    private boolean onWebViewLongPress() {
        WebView.HitTestResult hitTestResult = mWebView.getHitTestResult();
        if (hitTestResult == null) return false;
        int hitTestType = hitTestResult.getType();
        if (!BrowserLinkLongPress.isLinkHit(hitTestType)) return false;
        if (BrowserLinkLongPress.requiresHrefLookup(hitTestType)) {
            requestLinkHrefThenShowMenu(null);
            return true;
        }
        String linkUrl = hitTestResult.getExtra();
        if (!BrowserLinkLongPress.isCopyableLink(hitTestType, linkUrl)) return false;
        requestLinkHrefThenShowMenu(linkUrl);
        return true;
    }

    static String resolveLinkUrl(@Nullable String hitTestUrl, @Nullable String hrefUrl) {
        if (BrowserLinkLongPress.isOpenableLinkUrl(hitTestUrl)) return hitTestUrl;
        return hrefUrl;
    }

    private void requestLinkHrefThenShowMenu(@Nullable String fallbackLinkUrl) {
        Handler hrefHandler = new Handler(Looper.getMainLooper()) {
            @Override
            public void handleMessage(@NonNull Message message) {
                mCallbackGuard.run("requestFocusNodeHref", () -> {
                    String hrefUrl = message.getData().getString("url");
                    String anchorText = message.getData().getString("title");
                    String linkUrl = resolveLinkUrl(fallbackLinkUrl, hrefUrl);
                    if (BrowserLinkLongPress.isOpenableLinkUrl(linkUrl)) {
                        showLinkContextMenu(linkUrl, anchorText);
                    }
                });
            }
        };
        mWebView.requestFocusNodeHref(hrefHandler.obtainMessage());
    }

    void showLinkContextMenu(@NonNull String linkUrl, @Nullable String anchorText) {
        NativeAppLink.NativeAppTarget nativeAppTarget =
            NativeAppLink.resolveTarget(linkUrl);

        List<CharSequence> actions = new ArrayList<>();
        actions.add(mContext.getString(R.string.action_browser_copy_link_text));
        actions.add(mContext.getString(R.string.action_browser_copy_link_url));
        actions.add(mContext.getString(R.string.action_browser_open_link));
        actions.add(mContext.getString(R.string.action_browser_open_link_background));
        if (nativeAppTarget != null) {
            actions.add(mContext.getString(R.string.action_browser_open_in_native_app,
                nativeAppTarget.getAppDisplayName()));
        }
        actions.add(mContext.getString(R.string.action_browser_open_in_chrome));
        actions.add(mContext.getString(R.string.action_browser_create_session_for_link));

        CharSequence[] actionItems = actions.toArray(new CharSequence[0]);
        DialogUtils.showDismissibleOnTouchOutside(new AlertDialog.Builder(mContext)
            .setTitle(linkUrl)
            .setItems(actionItems, (dialog, which) -> {
                CharSequence selected = actionItems[which];
                if (selected.equals(mContext.getString(R.string.action_browser_copy_link_text))) {
                    copyLinkText(linkUrl, anchorText);
                } else if (selected.equals(mContext.getString(R.string.action_browser_copy_link_url))) {
                    copyLinkUrl(linkUrl);
                } else if (selected.equals(mContext.getString(R.string.action_browser_open_link))) {
                    mActions.openLinkInBrowser(linkUrl);
                } else if (selected.equals(mContext.getString(R.string.action_browser_open_link_background))) {
                    mActions.openLinkInBrowserBackground(linkUrl);
                } else if (nativeAppTarget != null && selected.equals(
                    mContext.getString(R.string.action_browser_open_in_native_app,
                        nativeAppTarget.getAppDisplayName()))) {
                    openLinkInNativeApp(linkUrl, nativeAppTarget);
                } else if (selected.equals(mContext.getString(R.string.action_browser_open_in_chrome))) {
                    if (route(SettingsLinkEntryPoint.EXTERNAL_BROWSER, linkUrl)) return;
                    ShareUtils.openUrlInChrome(mContext, linkUrl);
                } else {
                    if (route(SettingsLinkEntryPoint.SESSION_CREATE, linkUrl)) return;
                    copyLinkUrl(linkUrl);
                    mActions.createSessionForLink(linkUrl);
                }
            }));
    }

    private void openLinkInNativeApp(@NonNull String linkUrl,
                                     @NonNull NativeAppLink.NativeAppTarget nativeAppTarget) {
        if (route(SettingsLinkEntryPoint.NATIVE_APP, linkUrl)) return;
        if (!NativeAppLink.openInNativeApp(mContext, linkUrl, nativeAppTarget)) {
            mActions.openLinkInBrowser(linkUrl);
        }
    }

    private void copyLinkText(@NonNull String linkUrl, @Nullable String anchorText) {
        if (route(SettingsLinkEntryPoint.CLIPBOARD, linkUrl)) return;
        ShareUtils.copyTextToClipboard(mContext,
            BrowserLinkLongPress.linkTextClipboardValue(linkUrl, anchorText),
            mContext.getString(R.string.msg_browser_link_text_copied));
    }

    private void copyLinkUrl(@NonNull String linkUrl) {
        if (route(SettingsLinkEntryPoint.CLIPBOARD, linkUrl)) return;
        ShareUtils.copyTextToClipboard(mContext, linkUrl,
            mContext.getString(R.string.msg_browser_url_copied));
    }

    private boolean route(SettingsLinkEntryPoint point, String url) {
        if (mSettingsLinkRouter == null) return false;
        if (SettingsLinkEntryPolicy.decide(point, url) == SettingsLinkEntryDecision.ROUTE_INSTEAD) {
            mSettingsLinkRouter.route(url);
            return true;
        }
        return false;
    }
}
