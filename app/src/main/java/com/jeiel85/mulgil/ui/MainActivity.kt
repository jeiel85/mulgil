package com.jeiel85.mulgil.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.mulgil.core.Field
import com.jeiel85.mulgil.core.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("field", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val flow = remember(number) { Flow(Field(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) SEASONS[0] else flow.land.season
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (flow.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(flow, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("field", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("마른 땅이 하나도 남지 않았어요.", "물은 낮은 곳으로, 천천히 가요.", "돌아가는 길도 결국 닿아요.", "기다린 만큼 곱게 피었어요.", "오늘도 한 뼘씩 적셔 가요.")

private class Petal(var at: Offset, val speed: Offset, var life: Float, val size: Float, val turn: Float)

@Composable
private fun Play(flow: Flow, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val f = flow.land; val season = f.season; val n = f.w * f.h
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(flow.done) }
    var wet by remember { mutableStateOf(flow.wet) }
    // What is drawn follows what is so: plots swing round, water runs in, flowers open.
    val angle = remember { FloatArray(n) { flow.turns(it) * 90f } }
    val water = remember { FloatArray(n) { if (wet[it]) 1f else 0f } }
    val bloom = remember { FloatArray(n) { if (wet[it]) 1f else 0f } }
    val petals = remember { ArrayList<Petal>() }

    fun changed(turned: Boolean) {
        version++; save(flow.log)
        val now = flow.wet; val opened = (0 until n).any { now[it] && !wet[it] && f.bud(it) }; wet = now
        if (opened) sound.place((0 until n).count { now[it] && f.bud(it) }) else sound.tok(if (turned) .28f else .18f)
        if (turned) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (flow.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar + gap, w - gap, h - 210 * px)
        // A split screen can be lower than the bars; the field is then small, never of no size.
        val c = minOf(area.width / f.w, area.height / f.h, 110 * px).coerceAtLeast(6 * px)
        val origin = area.center - Offset(f.w * c / 2, f.h * c / 2)
        fun cellAt(p: Offset): Int? { val x = floor((p.x - origin.x) / c).toInt(); val y = floor((p.y - origin.y) / c).toInt(); return if (x in 0 until f.w && y in 0 until f.h) x + y * f.w else null }

        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                for (i in 0 until n) {
                    // A plot turns clockwise to where it should be, also when help turns it more than once.
                    val left = ((flow.turns(i) * 90f - angle[i]) % 360f + 360f) % 360f
                    angle[i] = (angle[i] + (if (left > 315f) left - 360f else left) * (dt * 16f).coerceAtMost(1f)) % 360f
                    water[i] += ((if (wet[i]) 1f else 0f) - water[i]) * (dt * 7f).coerceAtMost(1f)
                    bloom[i] += ((if (wet[i]) 1f else 0f) - bloom[i]) * (dt * (if (wet[i]) 4f else 9f)).coerceAtMost(1f)
                }
                petals.removeAll { p -> p.at += p.speed * dt; p.life -= dt * .16f; p.life <= 0 }
                if (finished && petals.size < 22 && Random.nextFloat() < dt * 4) petals += Petal(Offset(Random.nextFloat() * w, -12 * px), Offset((Random.nextFloat() - .3f) * 46 * px, (46 + Random.nextFloat() * 50) * px), 1f, (4 + Random.nextFloat() * 4) * px, Random.nextFloat() * 180f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${f.number}번째 들판, 물이 모두 닿았어요"; else -> "들판 ${n}칸 중 ${wet.count { it }}칸에 물이 닿았어요" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                down.consume(); var far = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) far = true
                    change.consume()
                    if (!change.pressed) break
                }
                if (!far) cellAt(down.position)?.let { if (flow.turn(it)) changed(true) }
            }
        }) {
            time; version
            field(f, origin, c, angle, water, bloom, time)
            for (p in petals) withTransform({ rotate(p.turn + p.life * 300f, p.at) }) { drawOval(Color(0xFFF7C4CF).copy(alpha = (p.life * 4).coerceAtMost(.9f)), p.at - Offset(p.size, p.size * .6f), Size(p.size * 2, p.size * 1.2f)) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${f.number}번째 들판", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = season.ink)
            Text(season.name, Modifier.weight(1f).padding(start = 10.dp), color = season.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", season.ink, setSound)
            Tool(Icons.Outlined.GridView, "꽃이 핀 들판 보기", season.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (f.number < 3) "칸을 톡 눌러 돌려서, 샘물을 모든 봉오리에 이어 주세요" else if (f.number < 6) "물이 닿은 봉오리는 꽃이 피어요" else "", Modifier.weight(1f).padding(start = 4.dp), color = season.ink)
            Tool(Icons.Outlined.Refresh, "처음 모양으로", season.ink) { flow.reset(); changed(false) }
            Tool(Icons.Outlined.Lightbulb, "한 칸 돌려 주기", season.ink) { if (flow.hint()) changed(false) }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("꽃 ${f.buds}송이가\n모두 피었어요", color = season.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[f.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = season.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(season.ink, season.ground)) { Text("다음 들판으로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Season, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 물을 댄 들판이\n없어요" else "꽃이 핀 들판\n${done}곳", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Field, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Field(i).let { it to portrait(it) } } }
            val light = card?.first?.season ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 들판" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Season) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
