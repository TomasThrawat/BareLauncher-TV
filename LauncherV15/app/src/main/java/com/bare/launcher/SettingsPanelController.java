package com.bare.launcher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Owns the unified settings menu UI and its cursor/page state.
 * Feature work is delegated to the activity so the existing overlay
 * lifecycle and option implementations remain unchanged.
 */
final class SettingsPanelController {
    interface Host {
        Context context();
        FrameLayout root();
        boolean isLauncherDestroyed();
        RingView ringView();
        View gearButton();
        View networkButton();
        int dp(int value);
        void anchorCardUnderGear(View card, int topMarginPx, int rightMarginPx);
        Interpolator menuIn();
        Interpolator menuOut();
        void ensureOverlayBackdropVisible();
        void dismissOverlayBackdropIfIdle();
        boolean isLetThroughKey(int keyCode);
        void openRemoteOptions(boolean manageHiddenApps);
        void openWallpaperPicker();
        void openSystemSettings();
        void exportSettings();
        void importSettings();
    }

    private static final int SPAGE_MAIN = 0;
    private static final int SPAGE_BACKUP = 1;

    private static final int SR_HIDE_APPS = 0;
    private static final int SR_KEYMAP = 1;
    private static final int SR_SET_WALLPAPER = 2;
    private static final int SR_BACKUP_MENU = 3;
    private static final int SR_SYSTEM = 4;
    private static final int SR_BACKUP = 5;
    private static final int SR_RESTORE = 6;

    private static final int[] SROWS_MAIN = {
            SR_HIDE_APPS, SR_KEYMAP, SR_SET_WALLPAPER, SR_BACKUP_MENU, SR_SYSTEM
    };
    private static final int[] SROWS_BACKUP = { SR_BACKUP, SR_RESTORE };

    private final Host host;
    private FrameLayout overlay;
    private android.widget.LinearLayout card;
    private android.widget.LinearLayout column;
    private int selectedRow;
    private int pendingCursor = SR_HIDE_APPS;
    private int page = SPAGE_MAIN;
    private int returnRowId = SR_BACKUP_MENU;

    SettingsPanelController(Host host) {
        this.host = host;
    }

    boolean isVisible() {
        return overlay != null && overlay.getVisibility() == View.VISIBLE;
    }

    void destroy() {
        overlay = null;
        card = null;
        column = null;
    }

    private int[] pageRows() {
        return page == SPAGE_BACKUP ? SROWS_BACKUP : SROWS_MAIN;
    }

    private static int rowLabelRes(int rowId) {
        switch (rowId) {
            case SR_HIDE_APPS:     return R.string.settings_row_manage_hidden;
            case SR_KEYMAP:        return R.string.settings_row_button_shortcuts;
            case SR_SET_WALLPAPER: return R.string.settings_row_set_wallpaper;
            case SR_BACKUP_MENU:   return R.string.settings_row_backup_menu;
            case SR_SYSTEM:        return R.string.settings_row_system_settings;
            case SR_BACKUP:        return R.string.settings_row_backup;
            case SR_RESTORE:       return R.string.settings_row_restore;
            default:               return R.string.settings_row_system_settings;
        }
    }

    private static boolean rowHasIndicator(int rowId) { return false; }
    private static String indicatorWidestText(int rowId) { return ""; }

    private static int mainRowIndex(int rowId) {
        for (int i = 0; i < SROWS_MAIN.length; i++) {
            if (SROWS_MAIN[i] == rowId) return i;
        }
        return 0;
    }

    private void equalizeRowWidths(android.widget.LinearLayout col) {
        int max = 0;
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (!(child instanceof android.widget.LinearLayout)) continue;
            child.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int w = child.getMeasuredWidth();
            if (w > max) max = w;
        }
        if (max <= 0) return;
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (!(child instanceof android.widget.LinearLayout)) continue;
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp == null) continue;
            lp.width = max;
            child.setLayoutParams(lp);
        }
    }

    private void build() {
        FrameLayout r = host.root();
        if (r == null) return;
        FrameLayout ov = new FrameLayout(host.context()) {
            @Override public boolean onTouchEvent(MotionEvent ev) {
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    android.widget.LinearLayout c = card;
                    if (c != null) {
                        float x = ev.getX(), y = ev.getY();
                        float l = c.getX(), t = c.getY();
                        float rt = l + c.getWidth(), b = t + c.getHeight();
                        if (x < l || x > rt || y < t || y > b) {
                            hide();
                            return true;
                        }
                    }
                }
                return super.onTouchEvent(ev);
            }
        };
        ov.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ov.setVisibility(View.GONE);
        ov.setClickable(true);
        ov.setFocusable(true);

        android.widget.LinearLayout newCard =
                new android.widget.LinearLayout(host.context());
        newCard.setOrientation(android.widget.LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xF21A1A1F);
        cardBg.setStroke(Math.max(1, host.dp(1) / 2), 0x1AFFFFFF);
        cardBg.setCornerRadius(host.dp(18));
        newCard.setBackground(cardBg);
        newCard.setPadding(host.dp(8), host.dp(7), host.dp(8), host.dp(7));
        newCard.setClipChildren(false);
        newCard.setClipToPadding(false);

        android.widget.LinearLayout newColumn =
                new android.widget.LinearLayout(host.context());
        newColumn.setOrientation(android.widget.LinearLayout.VERTICAL);
        newColumn.setClipChildren(false);
        newColumn.setClipToPadding(false);

        newCard.addView(newColumn, new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.TOP | Gravity.END;
        newCard.setLayoutParams(cardLp);
        ov.addView(newCard);
        r.addView(ov);
        overlay = ov;
        card = newCard;
        column = newColumn;
        page = SPAGE_MAIN;
        rebuildColumn();
    }

    private void rebuildColumn() {
        final android.widget.LinearLayout col = column;
        if (col == null) return;
        col.removeAllViews();
        for (int rowId : pageRows()) {
            android.widget.LinearLayout row = new android.widget.LinearLayout(host.context());
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(7));
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setCornerRadius(host.dp(9));
            rowBg.setColor(Color.TRANSPARENT);
            row.setBackground(rowBg);

            TextView label = new TextView(host.context());
            label.setText(rowLabelRes(rowId));
            label.setTextColor(0xCCFFFFFF);
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            android.widget.LinearLayout.LayoutParams labelLp =
                    new android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            labelLp.setMarginEnd(rowHasIndicator(rowId) ? host.dp(14) : 0);
            row.addView(label, labelLp);

            if (rowHasIndicator(rowId)) {
                TextView indicator = new TextView(host.context());
                indicator.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
                indicator.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                indicator.setSingleLine(true);
                indicator.setText(indicatorWidestText(rowId));
                indicator.setGravity(Gravity.END);
                indicator.measure(
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                indicator.setMinWidth(indicator.getMeasuredWidth());
                row.addView(indicator, new android.widget.LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            android.widget.LinearLayout.LayoutParams rowLp =
                    new android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = host.dp(2);
            col.addView(row, rowLp);
        }
        for (int i = 0; i < col.getChildCount(); i++) {
            final int idx = i;
            View row = col.getChildAt(i);
            row.setClickable(true);
            row.setOnClickListener(v -> {
                v.playSoundEffect(SoundEffectConstants.CLICK);
                selectedRow = idx;
                refreshRows();
                activateAt(idx);
            });
        }
        col.post(() -> {
            if (col != column) return;
            equalizeRowWidths(col);
        });
    }

    void show() {
        if (host.isLauncherDestroyed()) return;
        if (overlay == null) build();
        FrameLayout ov = overlay;
        final android.widget.LinearLayout menuCard = card;
        if (ov == null || menuCard == null) return;

        RingView rv = host.ringView();
        if (rv != null) rv.setVisibility(View.INVISIBLE);
        host.ensureOverlayBackdropVisible();

        page = SPAGE_MAIN;
        rebuildColumn();
        selectedRow = mainRowIndex(pendingCursor);
        pendingCursor = SR_HIDE_APPS;
        refreshRows();

        host.anchorCardUnderGear(menuCard, host.dp(78), host.dp(20));
        ov.setVisibility(View.VISIBLE);
        ov.bringToFront();
        ov.requestFocus();

        menuCard.animate().cancel();
        menuCard.setAlpha(0f);
        menuCard.setScaleX(0.94f);
        menuCard.setScaleY(0.86f);
        menuCard.setTranslationY(-host.dp(6));
        menuCard.post(() -> {
            if (menuCard != card) return;
            menuCard.setPivotX(menuCard.getWidth());
            menuCard.setPivotY(0f);
            menuCard.animate()
                    .alpha(1f)
                    .scaleX(1f).scaleY(1f)
                    .translationY(0f)
                    .setDuration(160)
                    .setInterpolator(host.menuIn())
                    .withLayer()
                    .start();
        });
    }

    void hide() {
        final FrameLayout ov = overlay;
        final android.widget.LinearLayout menuCard = card;
        if (ov == null) return;
        if (menuCard != null) {
            menuCard.animate().cancel();
            menuCard.animate()
                    .alpha(0f)
                    .scaleX(0.96f).scaleY(0.9f)
                    .translationY(-host.dp(4))
                    .setDuration(110)
                    .setInterpolator(host.menuOut())
                    .withLayer()
                    .withEndAction(() -> {
                        if (ov != overlay) return;
                        ov.setVisibility(View.GONE);
                        host.dismissOverlayBackdropIfIdle();
                    })
                    .start();
        } else {
            ov.setVisibility(View.GONE);
            host.dismissOverlayBackdropIfIdle();
        }
        View gear = host.gearButton();
        if (gear != null) gear.requestFocus();
        else {
            View network = host.networkButton();
            if (network != null) network.requestFocus();
        }
    }

    private void refreshRows() {
        android.widget.LinearLayout col = column;
        if (col == null) return;
        final int selectedBg = 0xFFEFEFEF;
        final int idleBg = Color.TRANSPARENT;
        final int idleText = 0xCCFFFFFF;
        final int selectedText = 0xFF111114;
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (!(child instanceof android.widget.LinearLayout)) continue;
            android.widget.LinearLayout row = (android.widget.LinearLayout) child;
            boolean selected = i == selectedRow;
            Drawable bg = row.getBackground();
            if (bg instanceof GradientDrawable) {
                ((GradientDrawable) bg).setColor(selected ? selectedBg : idleBg);
            }
            View labelView = row.getChildAt(0);
            if (labelView instanceof TextView) {
                ((TextView) labelView).setTextColor(selected ? selectedText : idleText);
            }
        }
        col.post(() -> {
            if (col != column) return;
            equalizeRowWidths(col);
        });
    }

    boolean handleKey(int keyCode) {
        int n = pageRows().length;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (n > 0) selectedRow = (selectedRow - 1 + n) % n;
                refreshRows();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (n > 0) selectedRow = (selectedRow + 1) % n;
                refreshRows();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                activateAt(selectedRow);
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                if (page != SPAGE_MAIN) returnToMain();
                else hide();
                return true;
        }
        if (host.isLetThroughKey(keyCode)) return false;
        return true;
    }

    private void enterPage(int newPage, int mainReturnRowId) {
        returnRowId = mainReturnRowId;
        page = newPage;
        selectedRow = 0;
        rebuildColumn();
        refreshRows();
    }

    private void returnToMain() {
        page = SPAGE_MAIN;
        rebuildColumn();
        selectedRow = mainRowIndex(returnRowId);
        refreshRows();
    }

    private void activateAt(int index) {
        int[] rows = pageRows();
        if (index < 0 || index >= rows.length) return;
        activateRow(rows[index]);
    }

    private void activateRow(int rowId) {
        switch (rowId) {
            case SR_HIDE_APPS:
                pendingCursor = SR_HIDE_APPS;
                hide();
                host.openRemoteOptions(true);
                break;
            case SR_KEYMAP:
                pendingCursor = SR_KEYMAP;
                hide();
                host.openRemoteOptions(false);
                break;
            case SR_BACKUP_MENU:
                enterPage(SPAGE_BACKUP, SR_BACKUP_MENU);
                break;
            case SR_SYSTEM:
                hide();
                host.openSystemSettings();
                break;
            case SR_SET_WALLPAPER:
                hide();
                host.openWallpaperPicker();
                break;
            case SR_BACKUP:
                hide();
                host.exportSettings();
                break;
            case SR_RESTORE:
                hide();
                host.importSettings();
                break;
            default:
                break;
        }
    }
}
