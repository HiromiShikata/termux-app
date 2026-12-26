package com.termux.app.tdpmconsole;

public final class TdpmDashboardUnavailableException extends RuntimeException {

    public TdpmDashboardUnavailableException(String reason) {
        super(reason);
    }
}
