package com.jeiel85.mulgil.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.mulgil.core.Field

/** The light a field lies in. */
class Season(val name: String, ground: Long, plot: Long, bed: Long, ink: Long) {
    val ground = Color(ground); val plot = Color(plot); val bed = Color(bed); val ink = Color(ink)
}
val SEASONS = listOf(
    Season("아침 들", 0xFFEFF3E4, 0xFFCFDFB2, 0xFFB5A482, 0xFF34402B),
    Season("한낮 논", 0xFF1F3B2C, 0xFF3C6A47, 0xFF8C7C5E, 0xFFEAF5E6),
    Season("노을 밭", 0xFFF7E6D3, 0xFFE6CC9F, 0xFFB08F6C, 0xFF4A3323),
    Season("달밤 뜰", 0xFF172238, 0xFF2B3F5B, 0xFF6C7180, 0xFFE3EAF6),
)
val Field.season get() = SEASONS[(number - 1) % SEASONS.size]
private val WATER = Color(0xFF58B2E6)
private val PETALS = listOf(0xFFF6A6BE, 0xFFFFF4F1, 0xFFF9D56E, 0xFFC9A7E8).map { Color(it) }
private val WAYS = listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f))

private fun DrawScope.flower(at: Offset, c: Float, open: Float, petal: Color) {
    drawCircle(Color(0xFF55793F), c * .13f, at); drawCircle(Color(0xFF86A860), c * .1f, at - Offset(c * .015f, c * .02f))
    if (open < .02f) return
    // It opens a little past its size and settles back.
    val grown = open * (1.3f - .3f * open); val long = c * .25f * grown; val wide = c * .17f * grown
    for (k in 0 until 6) withTransform({ rotate(k * 60f + 15f, at) }) {
        drawOval(lerp(petal, Color.Black, .12f), at + Offset(-wide / 2, -long), Size(wide, long))
        drawOval(petal, at + Offset(-wide * .38f, -long * .96f), Size(wide * .76f, long * .8f))
    }
    drawCircle(Color(0xFFF2B93B), c * .07f * grown, at); drawCircle(Color(0xFFFBE08C), c * .035f * grown, at - Offset(c * .012f, c * .012f))
}

private fun DrawScope.spring(at: Offset, c: Float, time: Float) {
    drawCircle(Color.Black.copy(alpha = .2f), c * .31f, at + Offset(0f, c * .03f))
    drawCircle(Color(0xFF63635D), c * .3f, at); drawCircle(Color(0xFF8D8D85), c * .3f, at, style = Stroke(c * .035f))
    drawCircle(lerp(WATER, Color.White, .25f), c * .21f, at)
    for (k in 0..1) { val phase = (time * .45f + k * .5f) % 1f; drawCircle(Color.White.copy(alpha = .7f * (1 - phase)), c * (.03f + .17f * phase), at, style = Stroke(c * .02f)) }
}

/** The field with every plot turned by [angle] degrees, water as far as [wet] says and flowers as far open as [bloom]. */
fun DrawScope.field(f: Field, origin: Offset, c: Float, angle: FloatArray, wet: FloatArray, bloom: FloatArray, time: Float) {
    val season = f.season
    val flowing = PathEffect.dashPathEffect(floatArrayOf(c * .1f, c * .22f), -time * c * .45f)
    for (i in 0 until f.w * f.h) {
        val x = i % f.w; val y = i / f.w; val mid = origin + Offset((x + .5f) * c, (y + .5f) * c)
        drawRoundRect(if ((x + y) % 2 == 0) season.plot else lerp(season.plot, season.ink, .06f), mid - Offset(c * .47f, c * .47f), Size(c * .94f, c * .94f), CornerRadius(c * .14f))
        withTransform({ rotate(angle[i], mid) }) {
            // Bank, bed, water and its glints, each over all arms of the plot before the next, so that the arms join cleanly in the middle.
            for ((width, color) in listOf(.38f to lerp(season.bed, Color.Black, .28f), .29f to season.bed, .29f to WATER.copy(alpha = wet[i]))) {
                for (d in 0..3) if (f.start[i] shr d and 1 == 1) drawLine(color, mid, mid + WAYS[d] * (c * .5f), c * width)
                drawCircle(color, c * width / 2, mid)
            }
            if (wet[i] > .05f) for (d in 0..3) if (f.start[i] shr d and 1 == 1) drawLine(Color.White.copy(alpha = .5f * wet[i]), mid, mid + WAYS[d] * (c * .5f), c * .045f, StrokeCap.Round, flowing)
        }
    }
    for (i in 0 until f.w * f.h) {
        val mid = origin + Offset((i % f.w + .5f) * c, (i / f.w + .5f) * c)
        if (i == f.spring) spring(mid, c, time) else if (f.bud(i)) flower(mid, c, bloom[i], PETALS[i % PETALS.size])
    }
}

/** A watered field as a picture, for the album. */
fun portrait(f: Field, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val c = side * .86f / maxOf(f.w, f.h); val n = f.w * f.h
        val angle = FloatArray(n) { i -> (0..3).first { Field.turn(f.start[i], it) == f.solved[i] } * 90f }
        field(f, center - Offset(f.w * c / 2, f.h * c / 2), c, angle, FloatArray(n) { 1f }, FloatArray(n) { 1f }, 0f)
    }
}
