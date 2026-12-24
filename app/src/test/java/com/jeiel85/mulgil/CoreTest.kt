package com.jeiel85.mulgil

import com.jeiel85.mulgil.core.Field
import com.jeiel85.mulgil.core.Flow
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    private val fields = (1..150).map { Field(it) }
    private fun has(openings: Int, d: Int) = openings shr d and 1 == 1

    @Test fun `the channels of every field reach every plot and never run in a ring`() = fields.forEach { f ->
        val n = f.w * f.h
        for (i in 0 until n) {
            assertTrue("field ${f.number} plot $i", Integer.bitCount(f.solved[i]) in 1..3)
            for (d in 0..3) if (has(f.solved[i], d)) assertTrue("field ${f.number} plot $i side $d", f.step(i, d)?.let { has(f.solved[it], (d + 2) % 4) } == true)
        }
        // As many joins as a tree has, and all of it reached: no ring.
        assertEquals("field ${f.number}", 2 * (n - 1), f.solved.sumOf { Integer.bitCount(it) })
        val flow = Flow(f); var asked = 0
        while (flow.hint()) asked++
        assertTrue(flow.done); assertTrue(asked <= n); assertTrue((0 until n).all { flow.open(it) == f.solved[it] })
        assertTrue("field ${f.number}", f.buds >= 2)
    }

    @Test fun `a field is the same every time and later ones are bigger`() {
        for (k in listOf(1, 8, 30)) { assertArrayEquals(Field(k).solved, Field(k).solved); assertArrayEquals(Field(k).start, Field(k).start); assertEquals(Field(k).spring, Field(k).spring) }
        assertEquals(16, fields[0].w * fields[0].h); assertEquals(48, fields.last().w * fields.last().h)
        assertTrue(fields.zipWithNext().all { (a, b) -> a.w * a.h <= b.w * b.h })
    }

    @Test fun `a field starts well mixed with the same channels turned`() = fields.forEach { f ->
        val n = f.w * f.h
        assertFalse("field ${f.number}", Flow(f).done)
        assertTrue("field ${f.number}", (0 until n).count { f.start[it] != f.solved[it] } >= n / 2)
        assertTrue((0 until n).all { i -> (0..3).any { Field.turn(f.start[i], it) == f.solved[i] } })
    }

    @Test fun `a tap turns a plot a quarter clockwise and four taps bring it round`() {
        assertEquals(2, Field.turn(1, 1)); assertEquals(1, Field.turn(8, 1)); assertEquals(10, Field.turn(5, 1)); assertEquals(3, Field.turn(9, 1)); assertEquals(4, Field.turn(1, 2))
        for (m in 0..15) { assertEquals(m, Field.turn(m, 4)); assertEquals(m, Field.turn(m, 0)); assertEquals(Integer.bitCount(m), Integer.bitCount(Field.turn(m, 3))) }
        val f = fields[3]; val flow = Flow(f)
        assertTrue(flow.turn(5)); assertEquals(Field.turn(f.start[5], 1), flow.open(5)); assertEquals(1, flow.turns(5))
        repeat(3) { flow.turn(5) }; assertEquals(f.start[5], flow.open(5)); assertEquals(0, flow.turns(5))
        assertFalse(flow.turn(-1)); assertFalse(flow.turn(f.w * f.h))
        flow.turn(2); flow.reset(); assertEquals("0".repeat(f.w * f.h), flow.log)
    }

    @Test fun `water passes only where two plots open toward each other`() = fields.take(60).forEach { f ->
        val flow = Flow(f); val random = Random(f.number)
        repeat(3) {
            repeat(10) { flow.turn(random.nextInt(f.w * f.h)) }
            val wet = flow.wet
            assertTrue(wet[f.spring])
            for (i in wet.indices) {
                val joined = (0..3).any { d -> has(flow.open(i), d) && f.step(i, d)?.let { wet[it] && has(flow.open(it), (d + 2) % 4) } == true }
                if (i != f.spring) assertEquals("field ${f.number} plot $i", joined, wet[i])
            }
        }
    }

    @Test fun `help finishes any field from any taps and then nothing turns`() = fields.take(90).forEach { f ->
        val flow = Flow(f); val random = Random(f.number)
        repeat(random.nextInt(60)) { flow.turn(random.nextInt(f.w * f.h)) }
        var asked = 0
        while (!flow.done) { assertTrue(flow.hint()); asked++; assertTrue("field ${f.number}", asked <= f.w * f.h) }
        assertFalse(flow.hint()); assertFalse(flow.turn(0)); assertTrue(flow.wet.all { it }); assertTrue(Flow(f, flow.log).done)
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val f = fields[10]; val flow = Flow(f); val n = f.w * f.h
        flow.turn(0); flow.turn(0); flow.turn(7)
        val again = Flow(f, flow.log); assertEquals(flow.log, again.log); assertEquals(2, again.turns(0)); assertEquals(1, again.turns(7))
        for (bad in listOf("", "x", "0".repeat(n - 1), "0".repeat(n + 1), "4" + "0".repeat(n - 1), "-1" + "0".repeat(n - 2))) assertEquals(bad, "0".repeat(n), Flow(f, bad).log)
    }
}
