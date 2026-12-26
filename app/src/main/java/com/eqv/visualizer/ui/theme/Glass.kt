package com.eqv.visualizer.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize

/** The page background behind every screen. */
fun Modifier.pageBackground(): Modifier = drawWithContent {
    drawRect(Brush.verticalGradient(listOf(Tone.bg, Tone.bgEnd)))
    drawContent()
}

/** Glass sheet without anything moving behind it: tinted fill, lit rim, light pooling at the bottom. */
fun Modifier.glass(radius: Dp): Modifier = clip(RoundedCornerShape(radius)).drawWithContent {
    glassFill()
    drawContent()
    glassRim(radius.toPx())
}

private fun ContentDrawScope.glassFill() {
    drawRect(Brush.linearGradient(listOf(Tone.glassTop, Tone.glassBottom), Offset.Zero, Offset(size.width * 0.35f, size.height)))
    val pool = 14.dp.toPx().coerceAtMost(size.height / 2)
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Tone.rimEnd), size.height - pool, size.height),
        Offset(0f, size.height - pool), Size(size.width, pool),
    )
}

private fun ContentDrawScope.glassRim(radius: Float) {
    val w = 1.2.dp.toPx()
    val r = (radius.coerceAtMost(size.minDimension / 2) - w / 2).coerceAtLeast(0f)
    drawRoundRect(
        Brush.verticalGradient(listOf(Tone.rim, Tone.rimEnd)),
        Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r), style = Stroke(w),
    )
}

/** What a [glassOver] panel sees through: a recording of the content marked with [backdropSource]. */
class Backdrop(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

fun Modifier.backdropSource(b: Backdrop): Modifier = this
    .onGloballyPositioned { b.origin = it.positionInRoot() }
    .drawWithContent {
        b.layer.record { this@drawWithContent.drawContent() }
        drawLayer(b.layer)
    }

/**
 * Real glass: blurs what's behind and bends it near the rim, like the edge of a thick sheet.
 * [blur] is how frosted it is.
 */
fun Modifier.glassOver(b: Backdrop, radius: Dp, blur: Dp = 14.dp): Modifier = composed {
    val layer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    val lens = remember { RuntimeShader(LENS) }
    onGloballyPositioned { pos = it.positionInRoot() }
        .clip(RoundedCornerShape(radius))
        .drawWithContent {
            val r = blur.toPx()
            lens.setFloatUniform("uSize", size.width, size.height)
            lens.setFloatUniform("uRadius", radius.toPx().coerceAtMost(size.minDimension / 2))
            lens.setFloatUniform("uRim", 18.dp.toPx())
            layer.renderEffect = RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(lens, "content"),
                RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP),
            ).asComposeRenderEffect()
            layer.record(size = size.toIntSize()) {
                drawRect(Tone.bg)
                translate(b.origin.x - pos.x, b.origin.y - pos.y) { drawLayer(b.layer) }
            }
            drawLayer(layer)
            glassFill()
            drawContent()
            glassRim(radius.toPx())
        }
}

/** Pulls the picture inward along the rim (rounded-rectangle distance), strongest at the very edge. */
private const val LENS = """
uniform shader content;
uniform float2 uSize;
uniform float uRadius;
uniform float uRim;
half4 main(float2 p) {
    float2 h = uSize * 0.5;
    float2 q = p - h;
    float2 d = abs(q) - h + uRadius;
    float dist = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - uRadius;
    float t = clamp(1.0 + dist / uRim, 0.0, 1.0);
    float2 n = d.x > 0.0 && d.y > 0.0 ? normalize(d) * sign(q) : (d.x > d.y ? float2(sign(q.x), 0.0) : float2(0.0, sign(q.y)));
    float2 s = clamp(p - n * t * t * uRim * 1.3, float2(1.0), uSize - 1.0);
    half4 c = content.eval(s);
    float l = dot(c.rgb, half3(0.3, 0.59, 0.11));
    return half4(clamp(mix(half3(l), c.rgb, 1.15), 0.0, 1.0) * c.a, c.a);
}
"""

/** A piece of solid colored candy glass: buttons, slider fills, color swatches. */
fun Modifier.candy(color: Color, radius: Dp): Modifier = clip(RoundedCornerShape(radius))
    .background(color)
    .drawWithContent {
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent), 0f, size.height * 0.6f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.34f)), size.height * 0.72f, size.height))
        drawContent()
        val w = 1.2.dp.toPx()
        val r = radius.toPx().coerceAtMost(size.minDimension / 2) - w / 2
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.12f))),
            Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r), style = Stroke(w),
        )
    }
