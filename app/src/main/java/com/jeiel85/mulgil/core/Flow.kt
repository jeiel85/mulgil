package com.jeiel85.mulgil.core

/** One field being played: how far each plot of [land] has been turned. [log] is an earlier [Flow.log]. */
class Flow(val land: Field, log: String = "") {
    private val turns = IntArray(land.w * land.h)

    init { if (log.length == turns.size && log.all { it in '0'..'3' }) log.forEachIndexed { i, c -> turns[i] = c - '0' } }

    fun turns(i: Int) = turns[i]
    fun open(i: Int) = Field.turn(land.start[i], turns[i])
    val log get() = turns.joinToString("")

    /** The plots the water reaches: it passes only where two plots open toward each other. */
    val wet: BooleanArray get() {
        val wet = BooleanArray(turns.size); val next = ArrayDeque(listOf(land.spring)); wet[land.spring] = true
        while (next.isNotEmpty()) {
            val i = next.removeFirst()
            for (d in 0..3) if (open(i) shr d and 1 == 1) {
                val to = land.step(i, d) ?: continue
                if (!wet[to] && open(to) shr (d + 2) % 4 and 1 == 1) { wet[to] = true; next += to }
            }
        }
        return wet
    }
    val done get() = wet.all { it }

    /** A quarter turn clockwise; false off the field or when the field is done. */
    fun turn(i: Int): Boolean {
        if (i !in turns.indices || done) return false
        turns[i] = (turns[i] + 1) % 4
        return true
    }

    fun reset() = turns.fill(0)

    /** Turns one plot that lies wrong the right way. False when done. */
    fun hint(): Boolean {
        if (done) return false
        val i = turns.indices.first { open(it) != land.solved[it] }
        while (open(i) != land.solved[i]) turns[i] = (turns[i] + 1) % 4
        return true
    }
}
