package com.bare.launcher

import java.util.HashMap
import java.util.regex.Pattern

/**
 * Pure Kotlin serializer / parser for the existing BLBK settings-backup format.
 * Header, keys, separators, sanitisation, and restore validation remain stable.
 */
object SettingsBackup {
    @JvmField val MAGIC: String = "BLBK"
    @JvmField val VERSION: Int = 1

    @JvmField val K_APP_ORDER: String = "app_order"
    @JvmField val K_HOME_COUNT: String = "home_count"
    @JvmField val K_KEY_MAP: String = "key_map"
    @JvmField val K_HIDDEN: String = "hidden_apps"

    @JvmStatic
    fun serialize(appOrder: String?, homeCount: Int, keyMap: String?, hiddenApps: String?): String {
        val sb = StringBuilder(256)
        sb.append(MAGIC).append('\t').append(VERSION).append('\n')
        appendLine(sb, K_APP_ORDER, appOrder)
        appendLine(sb, K_HOME_COUNT, homeCount.toString())
        appendLine(sb, K_KEY_MAP, keyMap)
        appendLine(sb, K_HIDDEN, hiddenApps)
        return sb.toString()
    }

    private fun appendLine(sb: StringBuilder, key: String, input: String?) {
        val value = (input ?: "").replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
        sb.append(key).append('\t').append(value).append('\n')
    }

    @JvmStatic
    fun parse(raw: String?): Parsed? {
        if (raw == null || raw.isEmpty()) return null
        val lines = Pattern.compile("\\r?\\n").split(raw, -1)
        if (lines.isEmpty()) return null

        val header = Pattern.compile("\t").split(lines[0], -1)
        if (header.size < 2 || header[0] != MAGIC) return null

        val version = try {
            Integer.parseInt(header[1].trim())
        } catch (_: NumberFormatException) {
            return null
        }
        if (version < 1 || version > VERSION) return null

        val values = HashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isEmpty()) continue
            val tab = line.indexOf('\t')
            if (tab <= 0) continue
            values[line.substring(0, tab)] = line.substring(tab + 1)
        }
        return Parsed(values)
    }

    class Parsed internal constructor(private val values: Map<String, String>) {
        fun has(key: String): Boolean = values.containsKey(key)

        fun str(key: String): String? = values[key]

        fun intVal(key: String, defaultValue: Int): Int {
            val value = values[key] ?: return defaultValue
            return try {
                Integer.parseInt(value.trim())
            } catch (_: NumberFormatException) {
                defaultValue
            }
        }
    }
}
