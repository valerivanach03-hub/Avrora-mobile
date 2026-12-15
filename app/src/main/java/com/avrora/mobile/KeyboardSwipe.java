package com.avrora.mobile;

import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;

/** Observes page gestures without consuming events or disturbing WebView scrolling. */
final class KeyboardSwipe {
    private final int threshold, edge;
    private int pointer = -1;
    private float startX, startY;
    private boolean startedWithInput;

    KeyboardSwipe(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        threshold = Math.max(ViewConfiguration.get(context).getScaledTouchSlop() * 2, Math.round(24 * density));
        edge = Math.round(24 * density);
    }

    private boolean keyboardVisible(View page) {
        WindowInsets insets = page.getRootWindowInsets();
        if (insets != null) {
            if (Build.VERSION.SDK_INT >= 30) return insets.isVisible(WindowInsets.Type.ime());
            if (insets.getSystemWindowInsetBottom() - insets.getStableInsetBottom() > threshold * 2) return true;
        }
        if (Build.VERSION.SDK_INT >= 30) return false;
        View root = page.getRootView();
        Rect visible = new Rect();
        root.getWindowVisibleDisplayFrame(visible);
        return root.getHeight() - visible.height() > Math.max(threshold * 4, root.getHeight() / 5);
    }

    boolean startedWithInput() { return startedWithInput; }

    void observe(View page, AddressField address, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getRawX();
                startY = event.getRawY();
                // An active address draft is sufficient, even before IME insets arrive.
                startedWithInput = ChromeScrollPolicy.trackInputDismiss(address != null && address.isEditingAddress(), keyboardVisible(page));
                pointer = startedWithInput && event.getX() >= edge && event.getX() <= page.getWidth() - edge
                    ? event.getPointerId(0) : -1;
                return;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                pointer = -1;
                return;
            case MotionEvent.ACTION_MOVE:
                if (pointer == -1 || event.getPointerCount() != 1 || event.getPointerId(0) != pointer) return;
                float dx = event.getRawX() - startX;
                float dy = event.getRawY() - startY;
                if (ChromeScrollPolicy.keyboardDismissSwipe(dx, dy, threshold)) {
                    pointer = -1;
                    // The WebView may already have taken focus on ACTION_DOWN.
                    // Restore the address by edit state, not focus or keyboard visibility.
                    if (address != null && address.cancelEditing()) {
                        page.requestFocus();
                        return;
                    }
                    InputMethodManager ime = (InputMethodManager) page.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (ime != null) ime.hideSoftInputFromWindow(page.getWindowToken(), 0);
                } else if (Math.abs(dx) >= threshold && Math.abs(dx) >= Math.abs(dy)) {
                    pointer = -1;
                }
                return;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                pointer = -1;
                startedWithInput = false;
                return;
            default:
        }
    }
}
