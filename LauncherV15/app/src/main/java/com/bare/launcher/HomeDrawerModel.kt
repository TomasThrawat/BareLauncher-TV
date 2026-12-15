package com.bare.launcher

import java.util.Collections

/**
 * Pure Kotlin geometry, navigation, and reorder logic for the TV-style
 * home-favourites row and pull-down app drawer.
 *
 * This class remains Android-free. Its index calculations and promotion /
 * demotion rules are covered by the existing JVM tests.
 */
object HomeDrawerModel {
    @JvmField val COLS: Int = 6
    @JvmField val CLOSE_DRAWER: Int = -1

    class MoveResult(
        @JvmField val homeCount: Int,
        @JvmField val index: Int
    )

    @JvmStatic
    fun clampHomeCount(homeCount: Int, size: Int): Int {
        val cap = minOf(COLS, maxOf(0, size))
        if (homeCount < 0) return 0
        if (homeCount > cap) return cap
        return homeCount
    }

    @JvmStatic
    fun defaultHomeCount(size: Int): Int = minOf(COLS, maxOf(0, size))

    @JvmStatic
    fun nonHomeBaseRow(homeCount: Int): Int = if (homeCount > 0) 1 else 0

    @JvmStatic
    fun rowCount(size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (size <= 0) return 0
        val nonHome = size - count
        val base = nonHomeBaseRow(count)
        if (nonHome <= 0) return if (base == 0) 0 else 1
        return base + (nonHome + COLS - 1) / COLS
    }

    @JvmStatic
    fun rowOf(index: Int, homeCount: Int): Int {
        if (homeCount > 0 && index < homeCount) return 0
        val j = index - homeCount
        return nonHomeBaseRow(homeCount) + j / COLS
    }

    @JvmStatic
    fun colOf(index: Int, homeCount: Int): Int {
        if (homeCount > 0 && index < homeCount) return index
        val j = index - homeCount
        return j % COLS
    }

    @JvmStatic
    fun rowLength(row: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (size <= 0 || row < 0 || row >= rowCount(size, count)) return 0
        if (count > 0 && row == 0) return count
        val firstIdx = firstIndexOfRow(row, count)
        return minOf(COLS, size - firstIdx)
    }

    @JvmStatic
    fun firstIndexOfRow(row: Int, homeCount: Int): Int {
        if (homeCount > 0 && row == 0) return 0
        val base = nonHomeBaseRow(homeCount)
        return homeCount + (row - base) * COLS
    }

    @JvmStatic
    fun indexAt(row: Int, col: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (col < 0 || col >= COLS) return -1
        val len = rowLength(row, size, count)
        if (col >= len) return -1
        return firstIndexOfRow(row, count) + col
    }

    @JvmStatic
    fun navLeft(index: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (index <= 0) return index
        return if (colOf(index, count) > 0) index - 1 else index
    }

    @JvmStatic
    fun navRight(index: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (index < 0 || index >= size - 1) return if (index < 0) 0 else index
        val row = rowOf(index, count)
        return if (colOf(index + 1, count) == 0 || rowOf(index + 1, count) != row) {
            index
        } else {
            index + 1
        }
    }

    @JvmStatic
    fun navUp(index: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (size <= 0) return CLOSE_DRAWER
        if (index < 0) return 0
        val row = rowOf(index, count)
        if (row == 0) return CLOSE_DRAWER
        val col = colOf(index, count)
        val targetRow = row - 1
        val len = rowLength(targetRow, size, count)
        if (len <= 0) return CLOSE_DRAWER
        val targetCol = minOf(col, len - 1)
        return indexAt(targetRow, targetCol, size, count)
    }

    @JvmStatic
    fun navDown(index: Int, size: Int, homeCount: Int): Int {
        val count = clampHomeCount(homeCount, size)
        if (size <= 0 || index < 0) return if (index < 0) 0 else index
        val row = rowOf(index, count)
        val col = colOf(index, count)
        val targetRow = row + 1
        val len = rowLength(targetRow, size, count)
        if (len <= 0) return index
        val targetCol = minOf(col, len - 1)
        return indexAt(targetRow, targetCol, size, count)
    }

    @JvmStatic
    fun <T> moveLeft(order: MutableList<T>, index: Int, homeCount: Int): MoveResult {
        val count = clampHomeCount(homeCount, order.size)
        if (index > 0 && colOf(index, count) > 0) {
            Collections.swap(order, index, index - 1)
            return MoveResult(count, index - 1)
        }
        return MoveResult(count, index)
    }

    @JvmStatic
    fun <T> moveRight(order: MutableList<T>, index: Int, homeCount: Int): MoveResult {
        val size = order.size
        val count = clampHomeCount(homeCount, size)
        if (index >= 0 && index < size - 1 &&
            rowOf(index + 1, count) == rowOf(index, count)
        ) {
            Collections.swap(order, index, index + 1)
            return MoveResult(count, index + 1)
        }
        return MoveResult(count, index)
    }

    @JvmStatic
    fun <T> moveUp(order: MutableList<T>, index: Int, homeCount: Int): MoveResult {
        val size = order.size
        val count = clampHomeCount(homeCount, size)
        if (index < 0 || size == 0) return MoveResult(count, maxOf(0, index))
        val row = rowOf(index, count)

        if (count == 0 && row == 0) {
            val app = order.removeAt(index)
            order.add(0, app)
            return MoveResult(1, 0)
        }
        if (row == 0) return MoveResult(count, index)

        val base = nonHomeBaseRow(count)
        if (row == base && count < COLS) {
            val app = order.removeAt(index)
            val dest = count
            order.add(dest, app)
            return MoveResult(count + 1, dest)
        }

        val col = colOf(index, count)
        val aboveLen = rowLength(row - 1, size, count)
        val targetCol = minOf(col, aboveLen - 1)
        val target = indexAt(row - 1, targetCol, size, count)
        if (target >= 0 && target != index) {
            Collections.swap(order, index, target)
            return MoveResult(count, target)
        }
        return MoveResult(count, index)
    }

    @JvmStatic
    fun <T> moveDown(order: MutableList<T>, index: Int, homeCount: Int): MoveResult {
        val size = order.size
        val count = clampHomeCount(homeCount, size)
        if (index < 0 || size == 0) return MoveResult(count, maxOf(0, index))
        val row = rowOf(index, count)

        if (count > 0 && row == 0) {
            val app = order.removeAt(index)
            val dest = count - 1
            order.add(dest, app)
            return MoveResult(count - 1, dest)
        }

        val col = colOf(index, count)
        val belowLen = rowLength(row + 1, size, count)
        if (belowLen <= 0) return MoveResult(count, index)
        val targetCol = minOf(col, belowLen - 1)
        val target = indexAt(row + 1, targetCol, size, count)
        if (target >= 0 && target != index) {
            Collections.swap(order, index, target)
            return MoveResult(count, target)
        }
        return MoveResult(count, index)
    }
}
