package com.termux.app.tdpmconsole;

public final class TdpmDashboardRow {

    public static final String COLUMN = "body";

    private TdpmDashboardRow() {
    }

    public static String[] columns() {
        return new String[] {COLUMN};
    }

    public static Object[] values(String body) {
        return new Object[] {body};
    }
}
