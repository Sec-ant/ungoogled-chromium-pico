package org.ungoogled.chromium.picoxr;

import static android.view.KeyEvent.*;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.LongSparseArray;
import android.view.ActionMode;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.EditText;
import java.util.List;

/** Translates physical shortcuts at the tab window boundary, before Chrome or its views dispatch. */
final class ShortcutWindow implements Window.Callback {
    private static final String SCHEME = "keyboard_shortcut_preference_scheme";
    private static final int MAC_OS = 1;

    static void install(Application app) {
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityPostCreated(Activity activity, Bundle state) {
                String name = activity.getClass().getName();
                if (name.equals("org.chromium.chrome.browser.ChromeTabbedActivity")
                        || name.equals("org.chromium.chrome.browser.ChromeTabbedActivity2")) {
                    Window window = activity.getWindow();
                    window.setCallback(new ShortcutWindow(activity, window.getCallback()));
                }
            }

            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
    }

    private final Activity activity;
    private final Window.Callback original;
    private final LongSparseArray<MacShortcut> pressed = new LongSparseArray<>();

    private ShortcutWindow(Activity activity, Window.Callback original) {
        this.activity = activity;
        this.original = original;
    }

    private MacShortcut binding(KeyEvent event, boolean shortcut) {
        int key = event.getKeyCode();
        long id = ((long) event.getDeviceId() << 32) | (key & 0xffffffffL);
        MacShortcut held = pressed.get(id);
        if (event.getAction() == ACTION_UP) {
            pressed.remove(id);
            return held;
        }
        if (event.getAction() != ACTION_DOWN) return null;
        if (event.getRepeatCount() > 0 || (shortcut && held != null)) return held;

        pressed.remove(id);
        if (!event.isFromSource(InputDevice.SOURCE_KEYBOARD) || KeyEvent.isModifierKey(key)
                || (!event.isMetaPressed() && !event.isAltPressed()) || event.isCtrlPressed()) {
            return null;
        }
        if (Settings.System.getInt(activity.getContentResolver(), SCHEME, 0) != MAC_OS) return null;
        View focus = activity.getCurrentFocus();
        var match = MacShortcut.translate(key, event.getMetaState(),
                focus != null && focus.onCheckIsTextEditor());
        // Key-up may arrive after Command was released or the focus changed.
        if (match != null) pressed.put(id, match);
        return match;
    }

    // The omnibox treats Alt+Backspace as forward delete. Blink handles the
    // Android binding itself, so only handle native editors here.
    private static void deleteToBoundary(EditText editor, boolean forward) {
        var text = editor.getText();
        int start = Math.min(editor.getSelectionStart(), editor.getSelectionEnd());
        int end = Math.max(editor.getSelectionStart(), editor.getSelectionEnd());
        if (start < 0) return;
        if (start == end) {
            if (forward) {
                end = TextUtils.indexOf(text, '\n', end);
                if (end < 0) end = text.length();
            } else {
                start = TextUtils.lastIndexOf(text, '\n', start - 1) + 1;
            }
        }
        if (start < end) text.delete(start, end);
    }

    private boolean dispatch(KeyEvent event, boolean shortcut) {
        var match = binding(event, shortcut);
        if (match == MacShortcut.SETTINGS) {
            if (event.getAction() == ACTION_DOWN && event.getRepeatCount() == 0) {
                activity.startActivity(new Intent().setClassName(activity,
                        "org.chromium.chrome.browser.settings.SettingsActivity"));
            }
            return true;
        }
        if (match != null) {
            if (match.modifiers() == META_ALT_ON
                    && (match.key() == KEYCODE_DEL || match.key() == KEYCODE_FORWARD_DEL)
                    && activity.getCurrentFocus() instanceof EditText editor) {
                if (event.getAction() == ACTION_DOWN) {
                    deleteToBoundary(editor, match.key() == KEYCODE_FORWARD_DEL);
                }
                return true;
            }
            int state = (event.getMetaState()
                    & ~(META_META_MASK | META_ALT_MASK | META_SHIFT_MASK | META_CTRL_MASK))
                    | match.modifiers();
            int physicalKey = event.getKeyCode();
            event = new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(),
                    match.key(), event.getRepeatCount(), state, event.getDeviceId(),
                    event.getScanCode(), event.getFlags(), event.getSource());
            // Blink and EditText consume Alt+arrows as cursor moves. The dedicated
            // Command+bracket chords always mean browser history, even while editing.
            if (match.modifiers() == META_ALT_ON
                    && (physicalKey == KEYCODE_LEFT_BRACKET || physicalKey == KEYCODE_RIGHT_BRACKET)) {
                if (event.getAction() == ACTION_DOWN && event.getRepeatCount() == 0) {
                    activity.onKeyDown(match.key(), event);
                }
                return true;
            }
        }
        return shortcut ? original.dispatchKeyShortcutEvent(event) : original.dispatchKeyEvent(event);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) { return dispatch(event, false); }

    // ViewRootImpl can retry an unhandled key as a shortcut, using the original event.
    @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) { return dispatch(event, true); }

    @Override public void onWindowFocusChanged(boolean focused) {
        if (!focused) pressed.clear();
        original.onWindowFocusChanged(focused);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) { return original.dispatchTouchEvent(e); }
    @Override public boolean dispatchTrackballEvent(MotionEvent e) { return original.dispatchTrackballEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return original.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent e) {
        return original.dispatchPopulateAccessibilityEvent(e);
    }
    @Override public void onPointerCaptureChanged(boolean captured) { original.onPointerCaptureChanged(captured); }
    @Override public void onAttachedToWindow() { original.onAttachedToWindow(); }
    @Override public void onDetachedFromWindow() { original.onDetachedFromWindow(); }
    @Override public void onContentChanged() { original.onContentChanged(); }
    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams params) {
        original.onWindowAttributesChanged(params);
    }
    @Override public boolean onSearchRequested() { return original.onSearchRequested(); }
    @Override public boolean onSearchRequested(SearchEvent e) { return original.onSearchRequested(e); }
    @Override public boolean onCreatePanelMenu(int id, Menu m) { return original.onCreatePanelMenu(id, m); }
    @Override public View onCreatePanelView(int id) { return original.onCreatePanelView(id); }
    @Override public boolean onPreparePanel(int id, View v, Menu m) { return original.onPreparePanel(id, v, m); }
    @Override public boolean onMenuOpened(int id, Menu m) { return original.onMenuOpened(id, m); }
    @Override public boolean onMenuItemSelected(int id, MenuItem item) { return original.onMenuItemSelected(id, item); }
    @Override public void onPanelClosed(int id, Menu m) { original.onPanelClosed(id, m); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
        return original.onWindowStartingActionMode(callback);
    }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) {
        return original.onWindowStartingActionMode(callback, type);
    }
    @Override public void onActionModeStarted(ActionMode mode) { original.onActionModeStarted(mode); }
    @Override public void onActionModeFinished(ActionMode mode) { original.onActionModeFinished(mode); }
    @Override public void onProvideKeyboardShortcuts(List<KeyboardShortcutGroup> groups, Menu menu, int id) {
        original.onProvideKeyboardShortcuts(groups, menu, id);
    }
}
