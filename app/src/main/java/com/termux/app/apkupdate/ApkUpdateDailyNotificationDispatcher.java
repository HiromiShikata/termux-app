package com.termux.app.apkupdate;

public final class ApkUpdateDailyNotificationDispatcher {

    private final ApkUpdateDailyNotificationGate gate;

    public ApkUpdateDailyNotificationDispatcher(ApkUpdateDailyNotificationGate gate) {
        this.gate = gate;
    }

    public boolean dispatchIfNotYetNotified(long nowEpochMillis, Runnable notification) {
        if (gate.hasNotifiedOnUtcDayOf(nowEpochMillis)) {
            return false;
        }
        notification.run();
        gate.recordNotified(nowEpochMillis);
        return true;
    }
}
