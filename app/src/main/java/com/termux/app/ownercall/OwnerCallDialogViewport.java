package com.termux.app.ownercall;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

public final class OwnerCallDialogViewport {

    private OwnerCallDialogViewport() {
    }

    @NonNull
    public static OwnerCallDialogGeometry resolve(@NonNull ViewGroup dialogParent,
                                                  @NonNull View terminalArea,
                                                  int screenHeightPixels,
                                                  int terminalRowHeightPixels) {
        Rect terminalBounds = new Rect(0, 0, terminalArea.getWidth(), terminalArea.getHeight());
        boolean terminalAreaIsDescendant = isDescendantOf(terminalArea, dialogParent);
        if (terminalAreaIsDescendant) {
            dialogParent.offsetDescendantRectToMyCoords(terminalArea, terminalBounds);
        } else {
            terminalBounds.set(0, 0, dialogParent.getWidth(), dialogParent.getHeight());
        }
        return OwnerCallDialogGeometry.resolve(screenHeightPixels, terminalBounds.left,
            terminalBounds.width(), dialogParent.getHeight() - terminalBounds.bottom,
            terminalAreaIsDescendant ? terminalRowHeightPixels : 0);
    }

    private static boolean isDescendantOf(View terminalArea, ViewGroup dialogParent) {
        View current = terminalArea;
        while (current.getParent() instanceof View) {
            current = (View) current.getParent();
            if (current == dialogParent) return true;
        }
        return false;
    }
}
