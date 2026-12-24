package com.jeiel85.mulgil.core

import kotlin.random.Random

/** Field [number]: plots with channels that, turned the right way, carry the spring's water everywhere. The number seeds it, so it is the same for everyone. */
class Field(val number: Int) {
    val w: Int
    val h: Int
    val spring: Int
    /** For each plot its openings when the water runs everywhere: 1 up, 2 right, 4 down, 8 left. */
    val solved: IntArray
    /** The openings each plot starts with: the same channels, turned. */
    val start: IntArray

    init {
        val size = SIZES[((number - 1) / 3).coerceAtMost(SIZES.lastIndex)]
        w = size.first; h = size.second
        val random = Random(number * 7919L + 13)
        val open = IntArray(w * h); spring = random.nextInt(w * h)
        // The channels grow from the spring, each time from any plot already reached, which branches more than one winding path would.
        val reached = arrayListOf(spring); val seen = BooleanArray(w * h).also { it[spring] = true }
        var idle = 0
        while (reached.size < w * h) {
            val from = reached.random(random)
            // A plot open on all four sides looks the same however it is turned, so there is none unless nothing else is left.
            val most = if (idle > 400) 4 else 3
            val ways = (0..3).filter { d -> most > Integer.bitCount(open[from]) && step(from, d)?.let { !seen[it] } == true }
            if (ways.isEmpty()) { idle++; continue }
            val d = ways.random(random); val to = step(from, d)!!
            open[from] = open[from] or (1 shl d); open[to] = open[to] or (1 shl (d + 2) % 4)
            seen[to] = true; reached += to; idle = 0
        }
        solved = open
        var turned: IntArray
        do turned = IntArray(w * h) { turn(open[it], random.nextInt(4)) } while (turned.indices.count { turned[it] != open[it] } < w * h / 2)
        start = turned
    }

    /** The plot next to [i] on side [d] (0 up, 1 right, 2 down, 3 left), or null at the edge. */
    fun step(i: Int, d: Int) = when (d) { 0 -> (i - w).takeIf { i >= w }; 1 -> (i + 1).takeIf { i % w < w - 1 }; 2 -> (i + w).takeIf { i < w * (h - 1) }; else -> (i - 1).takeIf { i % w > 0 } }
    /** A plot with one opening ends a channel: a flower grows there, except at the spring. */
    fun bud(i: Int) = i != spring && Integer.bitCount(start[i]) == 1
    val buds get() = start.indices.count { bud(it) }

    companion object {
        private val SIZES = listOf(4 to 4, 4 to 5, 5 to 5, 5 to 6, 5 to 7, 6 to 7, 6 to 8)
        /** [openings] after [quarters] quarter turns clockwise. */
        fun turn(openings: Int, quarters: Int) = (quarters and 3).let { k -> ((openings shl k) or (openings shr (4 - k))) and 15 }
    }
}
