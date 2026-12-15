package com.bare.launcher

/**
 * Pure Kotlin parse / serialize helpers for the launcher's persisted keymap
 * and hidden-app sets. The persisted formats and tolerant parsing rules are
 * intentionally unchanged.
 */
object KeymapStore {
    interface KeymapVisitor {
        fun put(keycode: Int, pkg: String)
    }

    interface Consumer<T> {
        fun accept(value: T)
    }

    @JvmStatic
    fun parseKeyMap(raw: String?, curatedKeycodes: IntArray?, visitor: KeymapVisitor): Boolean {
        if (raw == null || raw.isEmpty()) return false
        var dropped = false
        val n = raw.length
        var start = 0
        while (start < n) {
            val comma = raw.indexOf(',', start)
            val end = if (comma < 0) n else comma
            val eq = raw.indexOf('=', start)
            if (eq > start && eq < end - 1) {
                try {
                    val keycode = Integer.parseInt(raw.substring(start, eq))
                    val pkg = raw.substring(eq + 1, end)
                    if (pkg.isNotEmpty()) {
                        if (isCurated(keycode, curatedKeycodes)) visitor.put(keycode, pkg)
                        else dropped = true
                    }
                } catch (_: NumberFormatException) {
                    dropped = true
                }
            } else if (end > start) {
                dropped = true
            }
            start = end + 1
        }
        return dropped
    }

    @JvmStatic
    fun serializeKeyMap(keycodes: IntArray?, packages: Array<out String?>?): String {
        if (keycodes == null || packages == null) return ""
        if (keycodes.size != packages.size) {
            throw IllegalArgumentException(
                "keycodes/packages length mismatch: " + keycodes.size + " vs " + packages.size
            )
        }
        if (keycodes.isEmpty()) return ""
        val sb = StringBuilder(keycodes.size * 12)
        for (i in keycodes.indices) {
            val pkg = packages[i]
            if (pkg.isNullOrEmpty()) continue
            if (sb.isNotEmpty()) sb.append(',')
            sb.append(keycodes[i]).append('=').append(pkg)
        }
        return sb.toString()
    }

    @JvmStatic
    fun parseHiddenApps(raw: String?, sink: Consumer<String>) {
        if (raw == null || raw.isEmpty()) return
        val n = raw.length
        var start = 0
        while (start < n) {
            val comma = raw.indexOf(',', start)
            val end = if (comma < 0) n else comma
            if (end > start) sink.accept(raw.substring(start, end))
            start = end + 1
        }
    }

    @JvmStatic
    fun serializeHiddenApps(packages: Iterable<String?>?): String {
        if (packages == null) return ""
        val sb = StringBuilder(64)
        for (pkg in packages) {
            if (pkg.isNullOrEmpty()) continue
            if (sb.isNotEmpty()) sb.append(',')
            sb.append(pkg)
        }
        return sb.toString()
    }

    @JvmStatic
    fun isCurated(keycode: Int, curatedKeycodes: IntArray?): Boolean {
        if (curatedKeycodes == null) return false
        for (candidate in curatedKeycodes) {
            if (candidate == keycode) return true
        }
        return false
    }
}
