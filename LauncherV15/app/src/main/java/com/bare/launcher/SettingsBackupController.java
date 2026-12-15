package com.bare.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Handles the document-picker and UTF-8 file I/O for settings backup/restore. */
final class SettingsBackupController {
    interface Host {
        Context context();
        void startActivityForResult(Intent intent, int requestCode);
        int exportRequestCode();
        int importRequestCode();
        String buildBackupText();
        void applyBackup(SettingsBackup.Parsed parsed);
        void showToast(String message);
    }

    private static final String BACKUP_FILENAME = "barelauncher-settings.txt";
    private static final int MAX_BACKUP_BYTES = 1_000_000;

    private final Host host;

    SettingsBackupController(Host host) {
        this.host = host;
    }

    @SuppressWarnings("deprecation")
    void exportSettings() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, BACKUP_FILENAME);
        try {
            host.startActivityForResult(intent, host.exportRequestCode());
        } catch (Exception e) {
            host.showToast(host.context().getString(R.string.toast_no_file_picker));
        }
    }

    @SuppressWarnings("deprecation")
    void importSettings() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            host.startActivityForResult(intent, host.importRequestCode());
        } catch (Exception e) {
            host.showToast(host.context().getString(R.string.toast_no_file_picker));
        }
    }

    /** Returns true for either backup request code, including a cancelled result. */
    boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == host.exportRequestCode()) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                Uri uri = data.getData();
                if (uri != null) writeBackup(uri);
            }
            return true;
        }
        if (requestCode == host.importRequestCode()) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                Uri uri = data.getData();
                if (uri != null) readBackup(uri);
            }
            return true;
        }
        return false;
    }

    private void writeBackup(Uri uri) {
        String text = host.buildBackupText();
        try (OutputStream output = host.context().getContentResolver().openOutputStream(uri, "w")) {
            if (output == null) {
                host.showToast(host.context().getString(R.string.toast_backup_failed));
                return;
            }
            output.write(text.getBytes(StandardCharsets.UTF_8));
            output.flush();
            host.showToast(host.context().getString(R.string.toast_backup_saved));
        } catch (Exception e) {
            host.showToast(host.context().getString(R.string.toast_backup_failed));
        }
    }

    private void readBackup(Uri uri) {
        String raw;
        try (InputStream input = host.context().getContentResolver().openInputStream(uri)) {
            if (input == null) {
                host.showToast(host.context().getString(R.string.toast_restore_failed));
                return;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(8192);
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = input.read(buffer)) >= 0) {
                total += count;
                if (total > MAX_BACKUP_BYTES) {
                    host.showToast(host.context().getString(R.string.toast_restore_invalid));
                    return;
                }
                bytes.write(buffer, 0, count);
            }
            raw = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            host.showToast(host.context().getString(R.string.toast_restore_failed));
            return;
        }

        SettingsBackup.Parsed parsed = SettingsBackup.parse(raw);
        if (parsed == null) {
            host.showToast(host.context().getString(R.string.toast_restore_invalid));
            return;
        }
        host.applyBackup(parsed);
    }
}
