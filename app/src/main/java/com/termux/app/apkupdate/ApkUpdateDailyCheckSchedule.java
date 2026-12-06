package com.termux.app.apkupdate;

public final class ApkUpdateDailyCheckSchedule {

    public static final long ONE_DAY_MILLIS = 86_400_000L;

    private static final long ONE_MINUTE_MILLIS = 60_000L;

    private ApkUpdateDailyCheckSchedule() {
    }

    public static long computeInitialDelayMillis(long nowEpochMillis, int minuteOfDayUtc) {
        long targetMillisOfDay = minuteOfDayUtc * ONE_MINUTE_MILLIS;
        long nowMillisOfDay = Math.floorMod(nowEpochMillis, ONE_DAY_MILLIS);
        long delay = targetMillisOfDay - nowMillisOfDay;
        return delay > 0 ? delay : delay + ONE_DAY_MILLIS;
    }
}
