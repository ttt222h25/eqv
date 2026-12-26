package com.eqv.visualizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

/* Line icons on a 24-unit grid, all with the same 2-unit round stroke. */

private val round = Stroke(2f, cap = StrokeCap.Round)

@Composable
private fun Icon24(draw: DrawScope.() -> Unit) {
    Canvas(Modifier.size(24.dp)) { scale(size.width / 24f, Offset.Zero) { draw() } }
}

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1, y1), Offset(x2, y2), 2f, StrokeCap.Round)

@Composable
fun BackIcon(c: Color) = Icon24 {
    line(c, 14.5f, 5f, 7.5f, 12f)
    line(c, 7.5f, 12f, 14.5f, 19f)
}

@Composable
fun PlusIcon(c: Color) = Icon24 {
    line(c, 12f, 5f, 12f, 19f)
    line(c, 5f, 12f, 19f, 12f)
}

@Composable
fun PowerIcon(c: Color) = Icon24 {
    line(c, 12f, 3.5f, 12f, 11f)
    drawArc(c, -50f, 280f, false, Offset(4.5f, 5.2f), Size(15f, 15f), style = round)
}

@Composable
fun GridIcon(c: Color) = Icon24 {
    for (x in floatArrayOf(4.5f, 13.5f)) for (y in floatArrayOf(4.5f, 13.5f)) drawRoundRect(c, Offset(x, y), Size(6f, 6f), CornerRadius(1.8f), style = round)
}

@Composable
fun SleevesIcon(c: Color) = Icon24 {
    drawRoundRect(c, Offset(4f, 9f), Size(12f, 11f), CornerRadius(2.6f), style = round)
    line(c, 8f, 5.2f, 17.4f, 5.2f)
    drawArc(c, -90f, 90f, false, Offset(14.8f, 5.2f), Size(5.2f, 5.2f), style = round)
    line(c, 20f, 7.8f, 20f, 16.5f)
}

@Composable
fun RoomIcon(c: Color) = Icon24 {
    for ((sx, sy) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) scale(sx, sy, Offset(12f, 12f)) {
        line(c, 4f, 9f, 4f, 6.8f)
        drawArc(c, 180f, 90f, false, Offset(4f, 4f), Size(5.6f, 5.6f), style = round)
        line(c, 6.8f, 4f, 9f, 4f)
    }
}

@Composable
fun LabIcon(c: Color) = Icon24 {
    val h = floatArrayOf(1.2f, 5f, 8f, 4f, 1.2f)
    for (i in h.indices) line(c, 4f + 4f * i, 12f - h[i], 4f + 4f * i, 12f + h[i])
}

@Composable
fun SettingsIcon(c: Color) = Icon24 {
    line(c, 4f, 8f, 12f, 8f)
    line(c, 18f, 8f, 20f, 8f)
    line(c, 4f, 16f, 6f, 16f)
    line(c, 12f, 16f, 20f, 16f)
    drawCircle(c, 2.6f, Offset(15f, 8f), style = round)
    drawCircle(c, 2.6f, Offset(9f, 16f), style = round)
}
