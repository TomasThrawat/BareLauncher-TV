package com.bare.launcher

import java.util.HashMap
import java.util.regex.Pattern

/**
 * Pure Kotlin helpers for the persisted app-shelf order.
 *
 * The on-disk representation remains the same comma-separated package-name
 * string. These helpers deliberately stay Android-free for fast JVM tests.
 */
object AppOrder {
    @JvmStatic
    fun parse(raw: String?): MutableMap<String, Int> {
        val rank = HashMap<String, Int>()
        if (raw == null || raw.isEmpty()) return rank

        val parts = Pattern.compile(",").split(raw, -1)
        var idx = 0
        for (part in parts) {
            if (part.isEmpty()) continue
            if (!rank.containsKey(part)) {
                rank[part] = idx++
            }
        }
        return rank
    }

    @JvmStatic
    fun serialize(packageNames: List<String?>?): String {
        if (packageNames == null || packageNames.isEmpty()) return ""
        val sb = StringBuilder(packageNames.size * 24)
        var first = true
        for (pkg in packageNames) {
            if (pkg.isNullOrEmpty()) continue
            if (!first) sb.append(',')
            sb.append(pkg)
            first = false
        }
        return sb.toString()
    }
}
