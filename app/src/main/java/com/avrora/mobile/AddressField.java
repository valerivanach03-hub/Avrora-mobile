package com.avrora.mobile;

import android.content.Context;
import android.graphics.Rect;
import android.view.ActionMode;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

/** Distinguish a displayed page address from a draft; never erase a draft on a second tap. */
final class AddressField extends EditText {
    private String pageAddress = "";
    private boolean editing, captureGesture;
    private ActionMode pageSelection;
    private final GestureDetector gestures;

    AddressField(Context context) {
        super(context);
        setLongClickable(true);
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { return performClick(); }
            @Override public void onLongPress(MotionEvent e) { performLongClick(); }
        });
        gestures.setIsLongpressEnabled(true);
    }

    void setPageAddress(String value, boolean force) {
        pageAddress = value == null ? "" : value;
        if (editing && !force) return;
        editing = false;
        finishPageSelection();
        if (!pageAddress.contentEquals(getText())) setText(pageAddress);
    }

    boolean isEditingAddress() { return editing; }

    boolean cancelEditing() {
        if (!editing) return false;
        finishPageSelection();
        setPageAddress(pageAddress, true);
        setSelection(0);
        InputMethodManager ime = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (ime != null) ime.hideSoftInputFromWindow(getWindowToken(), 0);
        clearFocus();
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            captureGesture = !editing && !pageAddress.isEmpty();
        }
        if (!captureGesture) {
            // The empty start page and an existing draft keep normal EditText gestures.
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !editing) editing = true;
            return super.onTouchEvent(event);
        }
        gestures.onTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL)
            captureGesture = false;
        return true;
    }

    @Override public boolean performClick() {
        if (editing) return super.performClick();
        editing = true;
        requestFocus();
        setText("");
        showKeyboard();
        super.performClick();
        return true;
    }

    @Override public boolean performLongClick() {
        if (editing || pageAddress.isEmpty()) return super.performLongClick();
        editing = true;
        requestFocus();
        setText(pageAddress);
        selectAll();
        // Native floating action mode, with the platform's clipboard operations.
        pageSelection = startActionMode(new ActionMode.Callback2() {
            @Override public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                menu.add(0, android.R.id.copy, 0, android.R.string.copy).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                menu.add(0, android.R.id.cut, 1, android.R.string.cut).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                return true;
            }
            @Override public boolean onPrepareActionMode(ActionMode mode, Menu menu) { return false; }
            @Override public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                int id = item.getItemId();
                if (id != android.R.id.copy && id != android.R.id.cut) return false;
                selectAll();
                boolean handled = onTextContextMenuItem(id);
                mode.finish();
                if (id == android.R.id.cut && handled) showKeyboard();
                return handled;
            }
            @Override public void onDestroyActionMode(ActionMode mode) { if (pageSelection == mode) pageSelection = null; }
            @Override public void onGetContentRect(ActionMode mode, View view, Rect out) {
                out.set(getPaddingLeft(), 0, getWidth() - getPaddingRight(), getHeight());
            }
        }, ActionMode.TYPE_FLOATING);
        if (pageSelection == null) { showKeyboard(); }
        return true;
    }

    private void showKeyboard() {
        InputMethodManager ime = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (ime != null) ime.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
    }
    private void finishPageSelection() {
        if (pageSelection != null) { ActionMode mode = pageSelection; pageSelection = null; mode.finish(); }
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        if (!focused && editing) setPageAddress(pageAddress, true);
    }
    @Override public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP
                && !event.isCanceled() && editing) { cancelEditing(); return true; }
        return super.onKeyPreIme(keyCode, event);
    }
    @Override protected void onDetachedFromWindow() {
        finishPageSelection();
        super.onDetachedFromWindow();
    }
}
