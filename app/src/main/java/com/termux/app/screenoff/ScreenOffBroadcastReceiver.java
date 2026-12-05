package com.termux.app.screenoff;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import com.termux.shared.logger.Logger;

import java.io.IOException;
import java.util.concurrent.Executor;

public final class ScreenOffBroadcastReceiver extends BroadcastReceiver {

    private static final String LOG_TAG = "ScreenOffBroadcastReceiver";
    private final ScreenOffEventSender mSender;
    private final Executor mExecutor;

    public ScreenOffBroadcastReceiver(ScreenOffEventSender sender, Executor executor) {
        mSender = sender;
        mExecutor = executor;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
            return;
        }
        mExecutor.execute(() -> {
            try {
                mSender.send(System.currentTimeMillis());
            } catch (IOException | IllegalArgumentException failure) {
                Logger.logStackTraceWithMessage(LOG_TAG, "Failed to send screen-off event", failure);
            }
        });
    }

    public static ScreenOffBroadcastReceiver register(Context context, ScreenOffEventSender sender,
                                                       Executor executor) {
        ScreenOffBroadcastReceiver receiver = new ScreenOffBroadcastReceiver(sender, executor);
        context.registerReceiver(receiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        return receiver;
    }

    public static void unregister(Context context, ScreenOffBroadcastReceiver receiver) {
        context.unregisterReceiver(receiver);
    }
}
