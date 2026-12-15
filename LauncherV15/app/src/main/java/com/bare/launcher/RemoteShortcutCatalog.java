package com.bare.launcher;

import android.content.Context;
import android.view.KeyEvent;

/** Stable metadata for the launcher's remote-control shortcut rows. */
final class RemoteShortcutCatalog {
    static final int GLYPH_DOT = 0;
    static final int GLYPH_HAMBURGER = 1;
    static final int GLYPH_CC = 2;

    static final int[] KEYCODES = {
            KeyEvent.KEYCODE_PROG_RED,
            KeyEvent.KEYCODE_PROG_GREEN,
            KeyEvent.KEYCODE_PROG_YELLOW,
            KeyEvent.KEYCODE_PROG_BLUE,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_CAPTIONS,
    };

    static final int[] TAG_COLORS = {
            0xFFE5484D, 0xFF30A46C, 0xFFF5C518, 0xFF3E63DD, 0, 0,
    };

    static final int[] GLYPHS = {
            GLYPH_DOT, GLYPH_DOT, GLYPH_DOT, GLYPH_DOT, GLYPH_HAMBURGER, GLYPH_CC,
    };

    private final String[] labels = new String[KEYCODES.length];

    void loadLabels(Context context) {
        labels[0] = context.getString(R.string.key_red);
        labels[1] = context.getString(R.string.key_green);
        labels[2] = context.getString(R.string.key_yellow);
        labels[3] = context.getString(R.string.key_blue);
        labels[4] = context.getString(R.string.key_menu);
        labels[5] = context.getString(R.string.key_subtitle);
    }

    String[] labels() { return labels; }
}
