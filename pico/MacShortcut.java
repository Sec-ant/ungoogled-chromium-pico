package org.ungoogled.chromium.picoxr;

import static android.view.KeyEvent.*;

/** Chromium's Android equivalents for the Mac keyboard layout. */
record MacShortcut(int key, int modifiers) {
    private static final int CMD = META_META_ON;
    private static final int SHIFT = META_SHIFT_ON;
    private static final int OPTION = META_ALT_ON;
    private static final int CTRL = META_CTRL_ON;

    // The Android browser has no key binding for its settings activity.
    static final MacShortcut SETTINGS = new MacShortcut(KEYCODE_COMMA, CMD);

    static MacShortcut translate(int key, int state, boolean editing) {
        int mods = state & (CMD | SHIFT | OPTION | CTRL | META_SYM_ON | META_FUNCTION_ON);
        int shift = mods & SHIFT;
        if (editing && (mods == OPTION || mods == (OPTION | SHIFT))) {
            return switch (key) {
                case KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_UP,
                        KEYCODE_DPAD_DOWN -> new MacShortcut(key, CTRL | shift);
                // Ctrl+Shift+Backspace opens Chrome's clear browsing data dialog.
                case KEYCODE_DEL, KEYCODE_FORWARD_DEL ->
                        shift == 0 ? new MacShortcut(key, CTRL) : null;
                default -> null;
            };
        }
        if (editing && mods == (CMD | OPTION | SHIFT) && key == KEYCODE_V) {
            return new MacShortcut(KEYCODE_V, CTRL | SHIFT);
        }
        if (mods == (CMD | OPTION)) {
            return switch (key) {
                case KEYCODE_DPAD_LEFT -> new MacShortcut(KEYCODE_PAGE_UP, CTRL);
                case KEYCODE_DPAD_RIGHT -> new MacShortcut(KEYCODE_PAGE_DOWN, CTRL);
                case KEYCODE_DPAD_UP -> new MacShortcut(KEYCODE_F6, SHIFT);
                case KEYCODE_DPAD_DOWN -> new MacShortcut(KEYCODE_F6, 0);
                case KEYCODE_B -> new MacShortcut(KEYCODE_O, CTRL | SHIFT);
                case KEYCODE_F -> new MacShortcut(KEYCODE_K, CTRL);
                case KEYCODE_L -> new MacShortcut(KEYCODE_J, CTRL);
                case KEYCODE_U -> new MacShortcut(KEYCODE_U, CTRL);
                case KEYCODE_C, KEYCODE_I, KEYCODE_J -> new MacShortcut(key, CTRL | SHIFT);
                default -> null;
            };
        }
        if (mods != CMD && mods != (CMD | SHIFT)) return null;

        switch (key) {
            case KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT:
                if (editing) {
                    return new MacShortcut(key == KEYCODE_DPAD_LEFT
                            ? KEYCODE_MOVE_HOME : KEYCODE_MOVE_END, shift);
                }
                return shift == 0 ? new MacShortcut(key, OPTION) : null;
            case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN:
                return new MacShortcut(key == KEYCODE_DPAD_UP
                        ? KEYCODE_MOVE_HOME : KEYCODE_MOVE_END, (editing ? CTRL : 0) | shift);
        }
        if (shift != 0) {
            return switch (key) {
                case KEYCODE_LEFT_BRACKET -> new MacShortcut(KEYCODE_PAGE_UP, CTRL);
                case KEYCODE_RIGHT_BRACKET -> new MacShortcut(KEYCODE_PAGE_DOWN, CTRL);
                case KEYCODE_H -> new MacShortcut(KEYCODE_HOME, OPTION);
                case KEYCODE_J -> new MacShortcut(KEYCODE_J, CTRL);
                case KEYCODE_A, KEYCODE_B, KEYCODE_D, KEYCODE_G, KEYCODE_N,
                        KEYCODE_R, KEYCODE_T, KEYCODE_V, KEYCODE_W, KEYCODE_Z,
                        KEYCODE_EQUALS, KEYCODE_PLUS, KEYCODE_MINUS, KEYCODE_SLASH,
                        KEYCODE_DEL -> new MacShortcut(key, CTRL | SHIFT);
                default -> null;
            };
        }
        if (key >= KEYCODE_0 && key <= KEYCODE_9) return new MacShortcut(key, CTRL);
        if (key >= KEYCODE_NUMPAD_0 && key <= KEYCODE_NUMPAD_9) {
            return new MacShortcut(KEYCODE_0 + key - KEYCODE_NUMPAD_0, CTRL);
        }
        return switch (key) {
            case KEYCODE_LEFT_BRACKET -> new MacShortcut(KEYCODE_DPAD_LEFT, OPTION);
            case KEYCODE_RIGHT_BRACKET -> new MacShortcut(KEYCODE_DPAD_RIGHT, OPTION);
            case KEYCODE_Y -> new MacShortcut(KEYCODE_H, CTRL);
            case KEYCODE_COMMA -> SETTINGS;
            case KEYCODE_DEL, KEYCODE_FORWARD_DEL -> editing ? new MacShortcut(key, OPTION) : null;
            case KEYCODE_A, KEYCODE_C, KEYCODE_D, KEYCODE_F, KEYCODE_G,
                    KEYCODE_L, KEYCODE_N, KEYCODE_O, KEYCODE_P, KEYCODE_R,
                    KEYCODE_S, KEYCODE_T, KEYCODE_V, KEYCODE_W, KEYCODE_X, KEYCODE_Z,
                    KEYCODE_EQUALS, KEYCODE_PLUS, KEYCODE_MINUS, KEYCODE_NUMPAD_ADD,
                    KEYCODE_NUMPAD_SUBTRACT -> new MacShortcut(key, CTRL);
            case KEYCODE_B, KEYCODE_I, KEYCODE_U -> editing ? new MacShortcut(key, CTRL) : null;
            default -> null;
        };
    }
}
