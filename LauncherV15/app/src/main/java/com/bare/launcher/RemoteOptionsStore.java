package com.bare.launcher;

import android.content.SharedPreferences;
import android.util.ArraySet;
import android.util.SparseArray;

/** Owns the in-memory state and persistence lifecycle for remote options.
 *  The activity keeps direct collection references for its hot-path shelf
 *  filtering and key dispatch; mutations and serialization live here. */
final class RemoteOptionsStore {
    private final SparseArray<String> keyMap = new SparseArray<>();
    private final ArraySet<String> hiddenApps = new ArraySet<>();

    SparseArray<String> keyMap() { return keyMap; }
    ArraySet<String> hiddenApps() { return hiddenApps; }

    void loadKeyMap(SharedPreferences prefs, String preferenceKey, int[] supportedKeycodes) {
        keyMap.clear();
        String raw = prefs.getString(preferenceKey, null);
        boolean dropped = KeymapStore.parseKeyMap(raw, supportedKeycodes, keyMap::put);
        if (dropped) saveKeyMap(prefs, preferenceKey);
    }

    void saveKeyMap(SharedPreferences prefs, String preferenceKey) {
        int n = keyMap.size();
        int[] keycodes = new int[n];
        String[] packages = new String[n];
        for (int i = 0; i < n; i++) {
            keycodes[i] = keyMap.keyAt(i);
            packages[i] = keyMap.valueAt(i);
        }
        prefs.edit().putString(preferenceKey,
                KeymapStore.serializeKeyMap(keycodes, packages)).apply();
    }

    void loadHiddenApps(SharedPreferences prefs, String preferenceKey) {
        hiddenApps.clear();
        String raw = prefs.getString(preferenceKey, null);
        KeymapStore.parseHiddenApps(raw, hiddenApps::add);
    }

    void saveHiddenApps(SharedPreferences prefs, String preferenceKey) {
        prefs.edit().putString(preferenceKey,
                KeymapStore.serializeHiddenApps(hiddenApps)).apply();
    }

    void pruneKeyMap(SharedPreferences prefs, String preferenceKey, ArraySet<String> installedPackages) {
        if (keyMap.size() == 0 || installedPackages == null) return;
        boolean changed = false;
        for (int i = keyMap.size() - 1; i >= 0; i--) {
            String pkg = keyMap.valueAt(i);
            if (pkg == null || !installedPackages.contains(pkg)) {
                keyMap.removeAt(i);
                changed = true;
            }
        }
        if (changed) saveKeyMap(prefs, preferenceKey);
    }

    void pruneHiddenApps(SharedPreferences prefs, String preferenceKey, ArraySet<String> installedPackages) {
        if (hiddenApps.isEmpty() || installedPackages == null) return;
        boolean changed = false;
        for (int i = hiddenApps.size() - 1; i >= 0; i--) {
            if (!installedPackages.contains(hiddenApps.valueAt(i))) {
                hiddenApps.removeAt(i);
                changed = true;
            }
        }
        if (changed) saveHiddenApps(prefs, preferenceKey);
    }
}
