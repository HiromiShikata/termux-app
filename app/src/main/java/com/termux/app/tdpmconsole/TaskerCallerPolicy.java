package com.termux.app.tdpmconsole;

public final class TaskerCallerPolicy {

    public static final String TASKER_PACKAGE = "net.dinglisch.android.taskerm";

    private TaskerCallerPolicy() {
    }

    public static boolean isTasker(String callingPackage) {
        return TASKER_PACKAGE.equals(callingPackage);
    }
}
