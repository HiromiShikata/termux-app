package com.termux.app.ownercall;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.terminal.HostTmuxSessionName;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

public final class OwnerCallAlertBody {

    public static final long CALLED_AT_TOLERANCE_MILLIS = 120_000L;

    private OwnerCallAlertBody() {
    }

    @Nullable
    public static String select(@Nullable String document, @NonNull String sessionName, long alertedAtMillis) {
        if (document == null || document.isEmpty()) return null;
        String normalizedSessionName = HostTmuxSessionName.normalize(sessionName);
        OwnerCall selectedCall = null;
        Long selectedCalledAtMillis = null;
        for (OwnerCall call : new OwnerCallDocumentParser().parse(document)) {
            if (!normalizedSessionName.equals(call.getSessionName())) continue;
            Long calledAtMillis = calledAtMillisOrNull(call.getCalledAt());
            if (calledAtMillis == null || calledAtMillis < alertedAtMillis - CALLED_AT_TOLERANCE_MILLIS) continue;
            if (selectedCalledAtMillis == null || calledAtMillis > selectedCalledAtMillis) {
                selectedCall = call;
                selectedCalledAtMillis = calledAtMillis;
            }
        }
        if (selectedCall == null) return null;
        String displayText = OwnerCallBodyDisplayText.of(selectedCall.getBody()).getText();
        return displayText.isEmpty() ? null : displayText;
    }

    private static Long calledAtMillisOrNull(@Nullable String calledAt) {
        if (calledAt == null || calledAt.trim().isEmpty()) return null;
        try {
            return OffsetDateTime.parse(calledAt.trim()).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }
}
