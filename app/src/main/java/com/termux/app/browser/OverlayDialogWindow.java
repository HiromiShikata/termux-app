package com.termux.app.browser;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import com.termux.app.TermuxActivity;

public final class OverlayDialogWindow {
    private OverlayDialogWindow() {}

    public static void apply(Dialog dialog, boolean overlayShowing) {
        if (!overlayShowing) return;
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setType(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE);
    }

    public static <T extends Dialog> T show(Context context, T dialog) {
        apply(dialog, context instanceof TermuxActivity
            && ((TermuxActivity) context).isTerminalSessionOverlayShowing());
        dialog.show();
        return dialog;
    }

    public static AlertDialog showDismissibleOnTouchOutside(Context context, AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.setCanceledOnTouchOutside(true);
        return show(context, dialog);
    }
}
