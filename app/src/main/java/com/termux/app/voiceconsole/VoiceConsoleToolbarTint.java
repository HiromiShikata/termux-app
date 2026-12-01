package com.termux.app.voiceconsole;

import android.content.res.ColorStateList;
import android.widget.ImageButton;

import androidx.core.content.ContextCompat;

import com.termux.R;

public final class VoiceConsoleToolbarTint {

    private VoiceConsoleToolbarTint() {
    }

    public static int colorResourceFor(boolean consoleRunning) {
        return consoleRunning ? R.color.session_activity_tier_yellow : com.termux.shared.R.color.white;
    }

    public static void applyTo(ImageButton button, boolean consoleRunning) {
        int color = ContextCompat.getColor(button.getContext(), colorResourceFor(consoleRunning));
        button.setImageTintList(ColorStateList.valueOf(color));
    }
}
