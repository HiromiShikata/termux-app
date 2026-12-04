package com.termux.app.terminal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.termux.shared.logger.Logger;

public final class CallToUserAlertDismissReceiver extends BroadcastReceiver {

    private static final String LOG_TAG = "CallToUserAlertDismissReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String sessionName = intent == null
            ? null
            : intent.getStringExtra(CallToUserAlertNotifier.EXTRA_CALL_TO_USER_SESSION_NAME);
        if (sessionName == null || sessionName.isEmpty()) {
            Logger.logWarn(LOG_TAG, "A call alert dismissal arrived without a session name, so nothing is reposted");
            return;
        }
        CallToUserAlertNotifier.repostIfStillPending(context, sessionName);
    }
}
