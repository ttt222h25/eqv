package com.eqv.visualizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eqv.visualizer.settings.Preset
import com.eqv.visualizer.ui.theme.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where the stack stands: the front sleeve's center and one design unit, in px. */
private class StackLayout(val front: Offset, val unit: Float) {
    /** Lines through this point make the row run away from you. */
    private val away = Offset(front.x - 294f * unit, front.y - 691f * unit)

    /** Size relative to the front sleeve, [d] sleeves behind it (negative: pulled out). */
    fun scale(d: Float): Float = if (d >= 0f) 1f / (1f + 0.085f * d) else 1f - 0.22f * d

    fun center(d: Float, sway: Float): Offset {
        val s = scale(d)
        // The front one stands a little apart from the row, as if lifted out.
        val gap = 6f * unit * (1f - d.coerceIn(0f, 1f))
        return Offset(away.x + (front.x - away.x) * s + sway * unit, away.y + (front.y - away.y) * s + gap)
    }

    fun side(d: Float): Float = SLEEVE * unit * scale(d)
}

/** Side of a picture (the sleeve plus its transparent margin) in design units. */
private const val SLEEVE = 292f

/** The part of a picture the glass itself covers. */
private const val GLASS = 0.86f
private const val BEHIND = 7
private const val SWAY = 5f

/**
 * A row of glass sleeves, one per preset, from the first to the last. Drag toward you or down to
 * pull the front one out, back up to put it back; past either end it gives a little and springs
 * back. The sleeve that ends up in front is picked.
 */
@Composable
fun SleeveStack(
    presets: List<Preset>,
    active: Int,
    onShown: (Int) -> Unit,
    onPick: (Int) -> Unit,
    onOpen: () -> Unit,
    contentPadding: PaddingValues,
    reservedTop: Dp,
    reservedBottom: Dp,
    reservedEnd: Dp,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val n = presets.size
    val pos = remember { Animatable(active.toFloat()) }
    val sleeves = remember(presets) { SleeveArt.forPresets(presets) }
    val count by rememberUpdatedState(n)
    val shown by rememberUpdatedState(onShown)
    val pick by rememberUpdatedState(onPick)
    val open by rememberUpdatedState(onOpen)

    suspend fun settle(to: Int) {
        val target = to.coerceIn(0, count - 1)
        // Picked before the animation, so Edit right after a swipe opens the new one.
        pick(target)
        pos.animateTo(target.toFloat(), spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }

    // Switched from somewhere else (notification, tile, presets page): bring that one forward.
    LaunchedEffect(active, n) {
        val here = pos.targetValue.roundToInt()
        if (here != active) {
            if (abs(active - here) > BEHIND) pos.snapTo(active.toFloat()) else pos.animateTo(active.toFloat())
        }
    }
    LaunchedEffect(n) {
        snapshotFlow { pos.value.roundToInt().coerceIn(0, n - 1) }.distinctUntilChanged().collect { shown(it) }
    }
    // Decode the next few pictures before they're needed, off the main thread.
    LaunchedEffect(sleeves, Tone.dark) {
        val dark = Tone.dark
        snapshotFlow { pos.value.roundToInt() }.distinctUntilChanged().collect { at ->
            withContext(Dispatchers.IO) {
                for (d in listOf(-1, -2, BEHIND, BEHIND + 1, BEHIND + 2)) sleeves.getOrNull(at + d)?.let { SleeveArt.image(ctx, it, dark) }
            }
        }
    }

    fun Density.layout(size: Size): StackLayout {
        val top = contentPadding.calculateTopPadding().toPx() + reservedTop.toPx()
        val bottom = contentPadding.calculateBottomPadding().toPx() + reservedBottom.toPx()
        val w = size.width - reservedEnd.toPx()
        val unit = min(w / 372f, (size.height - top - bottom) / 440f).coerceAtLeast(0.1f)
        // Centered when there's width to spare (landscape, tablets), else like the design.
        return StackLayout(Offset(w / 2f + 42f * unit, size.height - bottom - 118f * unit), unit)
    }

    // The gesture below outlives layout changes (rotation, a card going away): always ask for the latest.
    val place by rememberUpdatedState { d: Density, size: Size -> d.layout(size) }

    Canvas(
        modifier
            .semantics {
                val at = pos.value.roundToInt().coerceIn(0, n - 1)
                contentDescription = "Preset ${presets[at].name}, ${at + 1} of $n"
                onClick("Edit") { open(); true }
                customActions = listOf(
                    CustomAccessibilityAction("Next preset") { scope.launch { settle(pos.targetValue.roundToInt() + 1) }; true },
                    CustomAccessibilityAction("Previous preset") { scope.launch { settle(pos.targetValue.roundToInt() - 1) }; true },
                )
            }
            .pointerInput(Unit) {
                val step = 96.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var moved = Offset.Zero
                    val speed = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                    val from = pos.value
                    val slop = awaitTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        moved = over
                    }
                    if (slop == null) {
                        // Lifted without moving: a tap on whichever sleeve is there.
                        if (currentEvent.changes.none { it.pressed }) {
                            val l = place(this, Size(size.width.toFloat(), size.height.toFloat()))
                            val base = from.roundToInt().coerceIn(0, count - 1)
                            val hit = (0..minOf(BEHIND, count - 1 - base)).firstOrNull { d ->
                                val c = l.center(d.toFloat(), 0f)
                                val half = l.side(d.toFloat()) * GLASS / 2
                                abs(down.position.x - c.x) < half && abs(down.position.y - c.y) < half
                            }
                            if (hit == 0) open() else if (hit != null) scope.launch { settle(base + hit) }
                        }
                        return@awaitEachGesture
                    }
                    fun follow() {
                        val p = from + (moved.x + moved.y) / step
                        scope.launch { pos.snapTo(held(p, count - 1)) }
                    }
                    follow()
                    drag(slop.id) { change ->
                        moved += change.position - change.previousPosition
                        speed.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                        follow()
                    }
                    val v = speed.calculateVelocity()
                    val fling = ((v.x + v.y) / step * 0.16f).coerceIn(-4f, 4f)
                    val target = (from + (moved.x + moved.y) / step + fling).roundToInt()
                    scope.launch { settle(target) }
                }
            },
    ) {
        val l = layout(size)
        val p = pos.value
        val dark = Tone.dark
        floorLight(l, sleeves[p.roundToInt().coerceIn(0, n - 1)].hue)
        val first = (floor(p).toInt() - 1).coerceAtLeast(0)
        val last = (ceil(p).toInt() + BEHIND).coerceAtMost(n - 1)
        for (i in last downTo first) {
            val d = i - p
            // Fades in at the far end; the one being pulled out fades away toward you.
            val alpha = if (d >= 0f) (BEHIND + 0.6f - d).coerceIn(0f, 1f) else (1f + d * 1.5f).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue
            val img = SleeveArt.image(ctx, sleeves[i], dark)
            val c = l.center(d, SWAY * sin(i * 2.3f) * d.coerceIn(0f, 1f))
            val side = l.side(d)
            if (dark && d < 1f && d > -0.5f) mirrored(img, c, side, alpha * (1f - abs(d)) * 0.3f)
            // In daylight, colors showing through each other turn muddy; a veil keeps the front one clean.
            if (!dark) picture(img, c, side, alpha * 0.8f, ColorFilter.tint(Color.White))
            picture(img, c, side, alpha)
        }
    }
}

/** Past the first or the last sleeve the row only gives a little, and less the further you pull. */
internal fun held(p: Float, last: Int): Float = when {
    p < 0f -> -GIVE * (1f - 1f / (1f - p))
    p > last -> last + GIVE * (1f - 1f / (1f + p - last))
    else -> p
}

private const val GIVE = 0.45f

private fun DrawScope.picture(img: ImageBitmap, c: Offset, side: Float, alpha: Float, filter: ColorFilter? = null) {
    val s = side.roundToInt()
    drawImage(
        img,
        dstOffset = IntOffset((c.x - side / 2).roundToInt(), (c.y - side / 2).roundToInt()),
        dstSize = IntSize(s, s),
        alpha = alpha,
        colorFilter = filter,
        filterQuality = FilterQuality.High,
    )
}

/** The front sleeve in the shiny black floor. */
private fun DrawScope.mirrored(img: ImageBitmap, c: Offset, side: Float, alpha: Float) {
    val floor = c.y + side * GLASS / 2 + 4.dp.toPx()
    scale(1f, -0.8f, Offset(c.x, floor)) { picture(img, c, side, alpha) }
    // Fades out with the distance from the glass.
    val end = floor + side * 0.42f
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Tone.bg), floor, end), Offset(0f, floor), Size(size.width, size.height - floor))
}

/** Colored light the front sleeve throws on the floor. */
private fun DrawScope.floorLight(l: StackLayout, hue: SleeveHue) {
    val c = l.center(0f, 0f) + Offset(0f, l.side(0f) * 0.46f)
    val r = l.side(0f) * 0.62f
    val color = Color(hue.argb)
    scale(1f, 0.34f, c) {
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = if (Tone.dark) 0.34f else 0.30f), Color.Transparent), c, r), r, c)
    }
}
