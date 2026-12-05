package com.termux.app.ownercall;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.terminal.HostTmuxSessionName;

public final class OwnerCallAlertBody {

    public static final long CALLED_AT_TOLERANCE_MILLIS = 120_000L;

    private OwnerCallAlertBody() {
    }

    @Nullable
    public static String select(@Nullable String document, @NonNull String sessionName, long alertedAtMillis) {
        return select(document, sessionName, alertedAtMillis, null);
    }

    @Nullable
    public static String select(@Nullable String document, @NonNull String sessionName, long alertedAtMillis,
                                @Nullable Long excludedCalledAtMillis) {
        OwnerCall selectedCall = selectCall(document, sessionName, alertedAtMillis, excludedCalledAtMillis);
        if (selectedCall == null) return null;
        String displayText = OwnerCallBodyDisplayText.of(selectedCall.getBody()).getText();
        return displayText.isEmpty() ? null : displayText;
    }

    @Nullable
    static Long selectCalledAtMillis(@Nullable String document, @NonNull String sessionName, long alertedAtMillis,
                                    @Nullable Long excludedCalledAtMillis) {
        OwnerCall selectedCall = selectCall(document, sessionName, alertedAtMillis, excludedCalledAtMillis);
        return selectedCall == null ? null : OwnerCallCalledAt.toEpochMillis(selectedCall.getCalledAt());
    }

    @Nullable
    private static OwnerCall selectCall(@Nullable String document, @NonNull String sessionName, long alertedAtMillis,
                                        @Nullable Long excludedCalledAtMillis) {
        if (document == null || document.isEmpty()) return null;
        String normalizedSessionName = HostTmuxSessionName.normalize(sessionName);
        OwnerCall selectedCall = null;
        Long selectedCalledAtMillis = null;
        for (OwnerCall call : new OwnerCallDocumentParser().parse(document)) {
            if (!normalizedSessionName.equals(call.getSessionName())) continue;
            Long calledAtMillis = OwnerCallCalledAt.toEpochMillis(call.getCalledAt());
            if (calledAtMillis == null || calledAtMillis < alertedAtMillis - CALLED_AT_TOLERANCE_MILLIS) continue;
            if (excludedCalledAtMillis != null && calledAtMillis <= excludedCalledAtMillis) continue;
            if (selectedCalledAtMillis == null || calledAtMillis > selectedCalledAtMillis) {
                selectedCall = call;
                selectedCalledAtMillis = calledAtMillis;
            }
        }
        if (selectedCall == null) return null;
        return selectedCall;
    }
}
