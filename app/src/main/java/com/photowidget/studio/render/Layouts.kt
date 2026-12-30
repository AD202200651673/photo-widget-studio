package com.photowidget.studio.render

import kotlin.random.Random

/** A cell in 0..1 canvas coordinates. */
data class Cell(val l: Float, val t: Float, val r: Float, val b: Float)

enum class LayoutType(val label: String, val count: Int) {
    SINGLE("Single photo", 1),
    TWO("Two photos", 2),
    THREE("Three photos", 3),
    FOUR("Four grid", 4),
    SIX("Six grid", 6),
    MIXED("Mixed sizes", 5),
    RANDOM("Random aesthetic", 5),
}

object Layouts {
    fun cells(layout: LayoutType, seed: Int): List<Cell> = when (layout) {
        LayoutType.SINGLE -> listOf(Cell(0f, 0f, 1f, 1f))
        LayoutType.TWO -> grid(2, 1)
        LayoutType.THREE -> listOf(Cell(0f, 0f, 0.6f, 1f), Cell(0.6f, 0f, 1f, 0.5f), Cell(0.6f, 0.5f, 1f, 1f))
        LayoutType.FOUR -> grid(2, 2)
        LayoutType.SIX -> grid(3, 2)
        LayoutType.MIXED -> listOf(
            Cell(0f, 0f, 0.66f, 0.66f), Cell(0.66f, 0f, 1f, 0.33f), Cell(0.66f, 0.33f, 1f, 0.66f),
            Cell(0f, 0.66f, 0.5f, 1f), Cell(0.5f, 0.66f, 1f, 1f),
        )
        LayoutType.RANDOM -> random(seed, LayoutType.RANDOM.count)
    }

    private fun grid(cols: Int, rows: Int) = (0 until rows).flatMap { y ->
        (0 until cols).map { x ->
            Cell(x / cols.toFloat(), y / rows.toFloat(), (x + 1) / cols.toFloat(), (y + 1) / rows.toFloat())
        }
    }

    /** Repeatedly splits the biggest cell; the same seed always gives the same collage. */
    private fun random(seed: Int, count: Int): List<Cell> {
        val rnd = Random(seed)
        val cells = mutableListOf(Cell(0f, 0f, 1f, 1f))
        while (cells.size < count) {
            val c = cells.maxByOrNull { (it.r - it.l) * (it.b - it.t) }!!
            cells.remove(c)
            val f = 0.38f + rnd.nextFloat() * 0.24f
            if (c.r - c.l >= c.b - c.t) {
                val x = c.l + (c.r - c.l) * f
                cells += c.copy(r = x)
                cells += c.copy(l = x)
            } else {
                val y = c.t + (c.b - c.t) * f
                cells += c.copy(b = y)
                cells += c.copy(t = y)
            }
        }
        return cells
    }
}
