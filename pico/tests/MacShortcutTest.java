package org.ungoogled.chromium.picoxr;

import static android.view.KeyEvent.*;

/** Mac chords are translated to the corresponding Android Chromium commands. */
public final class MacShortcutTest {
    private static final int CMD = META_META_ON;
    private static final int SHIFT = META_SHIFT_ON;
    private static final int OPTION = META_ALT_ON;
    private static final int CTRL = META_CTRL_ON;

    private static void check(boolean editing, int mods, int key, int outMods, int outKey) {
        var result = MacShortcut.translate(key, mods, editing);
        if (result == null || result.key() != outKey || result.modifiers() != outMods) {
            throw new AssertionError("Unexpected mapping for " + mods + "/" + key + ": " + result);
        }
    }

    private static void unchanged(boolean editing, int mods, int key) {
        if (MacShortcut.translate(key, mods, editing) != null) {
            throw new AssertionError("Shortcut must pass through: " + mods + "/" + key);
        }
    }

    public static void main(String[] args) {
        for (boolean editing : new boolean[]{false, true}) {
            check(editing, CMD | META_META_LEFT_ON, KEYCODE_T, CTRL, KEYCODE_T);
            check(editing, CMD | META_META_RIGHT_ON | SHIFT, KEYCODE_T, CTRL | SHIFT, KEYCODE_T);
            check(editing, CMD, KEYCODE_W, CTRL, KEYCODE_W);
            check(editing, CMD, KEYCODE_L, CTRL, KEYCODE_L);
            check(editing, CMD, KEYCODE_Y, CTRL, KEYCODE_H);
            check(editing, CMD | SHIFT, KEYCODE_J, CTRL, KEYCODE_J);
            check(editing, CMD | OPTION, KEYCODE_B, CTRL | SHIFT, KEYCODE_O);
            check(editing, CMD, KEYCODE_LEFT_BRACKET, OPTION, KEYCODE_DPAD_LEFT);
            check(editing, CMD | SHIFT, KEYCODE_LEFT_BRACKET, CTRL, KEYCODE_PAGE_UP);
            check(editing, CMD | OPTION, KEYCODE_DPAD_RIGHT, CTRL, KEYCODE_PAGE_DOWN);
            check(editing, CMD | SHIFT, KEYCODE_EQUALS, CTRL | SHIFT, KEYCODE_EQUALS);
            check(editing, CMD, KEYCODE_NUMPAD_9, CTRL, KEYCODE_9);
            unchanged(editing, 0, KEYCODE_T);
            unchanged(editing, CTRL, KEYCODE_T);
            unchanged(editing, CMD | CTRL, KEYCODE_T);
            unchanged(editing, CMD, KEYCODE_TAB);
            unchanged(editing, CMD, KEYCODE_SPACE);
            unchanged(editing, CMD, KEYCODE_Q);
            unchanged(editing, CMD, KEYCODE_H);
        }
        check(false, CMD, KEYCODE_DPAD_LEFT, OPTION, KEYCODE_DPAD_LEFT);
        check(true, CMD, KEYCODE_DPAD_LEFT, 0, KEYCODE_MOVE_HOME);
        check(true, CMD | SHIFT, KEYCODE_DPAD_RIGHT, SHIFT, KEYCODE_MOVE_END);
        check(true, OPTION | SHIFT, KEYCODE_DPAD_LEFT, CTRL | SHIFT, KEYCODE_DPAD_LEFT);
        check(true, OPTION, KEYCODE_DEL, CTRL, KEYCODE_DEL);
        check(true, CMD | SHIFT, KEYCODE_V, CTRL | SHIFT, KEYCODE_V);
        unchanged(false, OPTION, KEYCODE_DPAD_LEFT);
        unchanged(true, OPTION | SHIFT, KEYCODE_DEL);
    }
}
