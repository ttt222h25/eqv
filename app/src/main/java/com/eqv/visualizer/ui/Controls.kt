package com.eqv.visualizer.ui

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.eqv.visualizer.settings.BaseColors
import com.eqv.visualizer.settings.ColorMode
import com.eqv.visualizer.settings.ColorSpec
import com.eqv.visualizer.ui.theme.Tone
import com.eqv.visualizer.ui.theme.candy
import com.eqv.visualizer.ui.theme.glass
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Small label above a [Group]. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Tone.textDim,
        modifier = modifier.padding(start = 28.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}

/**
 * The building block of every page: an optional title, then rows on one rounded surface.
 * Pages are a stack of these, so everything lines up the same way everywhere.
 */
@Composable
fun Group(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionTitle(title) else Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .glass(28.dp)
                .padding(vertical = 8.dp),
            content = content,
        )
    }
}

/** Grey explanation text. Inside a [Group] it lines up with the rows; outside, with the cards. */
@Composable
fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
    )
}

@Composable
fun SwitchRow(label: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall)
        }
        EqvSwitch(checked)
    }
}

/** The switch itself (its row handles the tap): a groove with a glass block that slides over. */
@Composable
private fun EqvSwitch(on: Boolean) {
    val t by animateFloatAsState(if (on) 1f else 0f, label = "switch")
    Box(
        Modifier.size(54.dp, 32.dp).then(if (on) Modifier.candy(Tone.accent, 13.dp) else Modifier.clip(RoundedCornerShape(13.dp)).background(Tone.groove).border(1.2.dp, Tone.line, RoundedCornerShape(13.dp))),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset { IntOffset((4.dp + 22.dp * t).roundToPx(), 0) }.size(24.dp).clip(RoundedCornerShape(9.dp)).background(if (on || !Tone.dark) Color.White else Tone.textFaint))
    }
}

/** Slider with its label and value on top. [steps] like Material's. */
@Composable
fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String = { "%.2f".format(it) },
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(format(value), style = MaterialTheme.typography.labelLarge, color = Tone.textDim)
        }
        EqvSlider(value, range, onChange, Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), steps = steps)
    }
}

/**
 * Chunky slider: a groove that fills with candy glass, with a white block as the thumb. Tap or
 * drag anywhere on it. [steps] works like Material's (number of stops between the ends).
 */
@Composable
fun EqvSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    onChangeFinished: (() -> Unit)? = null,
) {
    val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
    val onChangeState by rememberUpdatedState(onChange)
    val onFinishedState by rememberUpdatedState(onChangeFinished)
    fun valueAt(x: Float, width: Float, pad: Float): Float {
        var f = ((x - pad) / (width - 2 * pad)).coerceIn(0f, 1f)
        if (steps > 0) f = kotlin.math.round(f * (steps + 1)) / (steps + 1)
        return range.start + f * span
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, range, steps)
                if (enabled) {
                    setProgress { v -> onChangeState(v.coerceIn(range.start, range.endInclusive)); true }
                }
            }
            .then(
                if (!enabled) Modifier else Modifier
                    .pointerInput(range, steps) {
                        val pad = SliderPad.toPx()
                        detectTapGestures { o ->
                            onChangeState(valueAt(o.x, size.width.toFloat(), pad))
                            onFinishedState?.invoke()
                        }
                    }
                    .pointerInput(range, steps) {
                        val pad = SliderPad.toPx()
                        detectHorizontalDragGestures(
                            onDragEnd = { onFinishedState?.invoke() },
                            onDragCancel = { onFinishedState?.invoke() },
                        ) { change, _ ->
                            change.consume()
                            onChangeState(valueAt(change.position.x, size.width.toFloat(), pad))
                        }
                    },
            ),
    ) {
        val pad = SliderPad.toPx()
        val x = pad + fraction * (size.width - 2 * pad)
        val r = CornerRadius(13.dp.toPx())
        val w = 1.2.dp.toPx()
        drawRoundRect(Tone.groove, cornerRadius = r)
        drawRoundRect(Brush.verticalGradient(listOf(Tone.line, Color.Transparent)), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, style = Stroke(w))
        val filled = Size(x + pad, size.height)
        val fill = if (enabled) Tone.accent else Tone.textFaint
        drawRoundRect(fill, size = filled, cornerRadius = r)
        drawRoundRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.34f), 0.55f to Color.Transparent, 0.78f to Color.Transparent, 1f to Color.White.copy(alpha = 0.34f)),
            size = filled, cornerRadius = r,
        )
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.1f))),
            Offset(w / 2, w / 2), Size(filled.width - w, filled.height - w), r, style = Stroke(w),
        )
        val t = size.height - 10.dp.toPx()
        drawRoundRect(Color(0x40400020), Offset(x - t / 2, 6.5.dp.toPx()), Size(t, t), CornerRadius(9.dp.toPx()))
        drawRoundRect(if (enabled) Color.White else Tone.textDim, Offset(x - t / 2, 5.dp.toPx()), Size(t, t), CornerRadius(9.dp.toPx()))
    }
}

/** Half the thumb plus its margin, so it always sits inside the groove. */
private val SliderPad = 18.dp

@Composable
fun IntSliderRow(label: String, value: Int, range: IntRange, suffix: String = "", step: Int = 1, onChange: (Int) -> Unit) {
    SliderRow(
        label = label,
        value = value.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        format = { "${it.roundToInt()}$suffix" },
        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        onChange = { onChange(((it.roundToInt() - range.first) / step) * step + range.first) },
    )
}

/** Single-choice chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceRow(label: String?, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        if (label != null) Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (o in options) Chip(name(o), o == selected) { onSelect(o) }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) Tone.picked else Tone.groove)
            .border(1.2.dp, if (selected) Tone.rim else Color.Transparent, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) Tone.text else Tone.textDim)
    }
}

/** One option of a single choice, with a short explanation under it. */
@Composable
fun RadioRow(title: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(9.dp)).background(Tone.groove).border(1.5.dp, if (selected) Tone.accent else Tone.line, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(14.dp).candy(Tone.accent, 5.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun NavRow(title: String, sub: String? = null, trailing: String = "›", value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = if (sub == null) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall)
        }
        if (value != null) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = Tone.textDim, maxLines = 1)
            Spacer(Modifier.width(10.dp))
        }
        Text(trailing, style = MaterialTheme.typography.titleMedium, color = Tone.textFaint)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .glass(28.dp),
    ) { content() }
}

// ============================================================================ color

private val modeNames = mapOf(
    ColorMode.SOLID to "Solid",
    ColorMode.GRADIENT to "Gradient",
    ColorMode.RAINBOW to "Rainbow",
    ColorMode.ALBUM to "Album",
    ColorMode.BANDS to "Per band",
)

/** Full editor for a layer's [ColorSpec]. */
@Composable
fun ColorSpecEditor(spec: ColorSpec, onChange: (ColorSpec) -> Unit) {
    ChoiceRow("Type", ColorMode.entries, spec.mode, { modeNames[it] ?: it.name }) { onChange(spec.copy(mode = it)) }
    when (spec.mode) {
        ColorMode.SOLID -> ColorRow("Color", spec.primary) { onChange(spec.copy(primary = it)) }
        ColorMode.GRADIENT -> {
            ColorRow("From", spec.primary) { onChange(spec.copy(primary = it)) }
            ColorRow("To", spec.secondary) { onChange(spec.copy(secondary = it)) }
        }
        ColorMode.RAINBOW -> SliderRow("Cycle speed", spec.rainbowSpeed, 0f..1f, { "%.2f/s".format(it) }) { onChange(spec.copy(rainbowSpeed = it)) }
        ColorMode.ALBUM -> {
            Hint("Uses the 3 dominant colors of the current album art. These colors are the fallback when no art is available.")
            ColorRow("Fallback 1", spec.primary) { onChange(spec.copy(primary = it)) }
            ColorRow("Fallback 2", spec.secondary) { onChange(spec.copy(secondary = it)) }
        }
        ColorMode.BANDS -> {
            ColorRow("Bass", spec.primary) { onChange(spec.copy(primary = it)) }
            ColorRow("Mids", spec.secondary) { onChange(spec.copy(secondary = it)) }
            ColorRow("Treble", spec.tertiary) { onChange(spec.copy(tertiary = it)) }
        }
    }
    SliderRow("Glow / bloom", spec.glow, 0f..1f, { "${(it * 100).roundToInt()}%" }) { onChange(spec.copy(glow = it)) }
    SliderRow("Opacity", spec.opacity, 0.05f..1f, { "${(it * 100).roundToInt()}%" }) { onChange(spec.copy(opacity = it)) }
}

@Composable
fun ColorRow(label: String, color: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(hex(color), style = MaterialTheme.typography.labelLarge, color = Tone.textDim)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(34.dp).candy(Color(color), 12.dp).border(1.dp, Tone.line, RoundedCornerShape(12.dp)))
    }
    if (open) ColorPickerDialog(color, onDismiss = { open = false }) {
        onChange(it)
        open = false
    }
}

fun hex(c: Int) = "#%06X".format(c and 0xFFFFFF)

private val swatches = listOf(
    0xFFF5006F.toInt(), BaseColors.WHITE, 0xFFFF1F1F.toInt(), 0xFFFF6A00.toInt(), 0xFFFFC400.toInt(), 0xFF39FF88.toInt(),
    0xFF00E5FF.toInt(), 0xFF2F6BFF.toInt(), 0xFF9D4DFF.toInt(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hsv0 = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv0[0]) }
    var s by remember { mutableFloatStateOf(hsv0[1]) }
    var v by remember { mutableFloatStateOf(hsv0[2]) }
    var hexText by remember { mutableStateOf(hex(initial)) }
    val current = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
    fun setFrom(c: Int) {
        val t = FloatArray(3)
        android.graphics.Color.colorToHSV(c, t)
        h = t[0]; s = t[1]; v = t[2]
        hexText = hex(c)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tone.surface,
        title = { Text("Pick color", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(52.dp).candy(Color(current), 18.dp))
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in swatches) {
                        Box(
                            Modifier.size(34.dp).candy(Color(c), 12.dp)
                                .border(1.dp, Tone.line, RoundedCornerShape(12.dp)).clickable { setFrom(c) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(
                        Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }),
                    ),
                )
                PickerSlider("Hue", h, 0f..360f) { h = it; hexText = hex(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))) }
                PickerSlider("Saturation", s, 0f..1f) { s = it; hexText = hex(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))) }
                PickerSlider("Brightness", v, 0f..1f) { v = it; hexText = hex(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))) }
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { t ->
                        hexText = t
                        parseHex(t)?.let { c ->
                            val tmp = FloatArray(3)
                            android.graphics.Color.colorToHSV(c, tmp)
                            h = tmp[0]; s = tmp[1]; v = tmp[2]
                        }
                    },
                    singleLine = true,
                    label = { Text("Hex") },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text("Use", style = MaterialTheme.typography.labelLarge, color = Tone.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Tone.textDim) } },
    )
}

@Composable
private fun PickerSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(84.dp))
        EqvSlider(value, range, onChange, Modifier.weight(1f).padding(vertical = 5.dp))
    }
}

fun parseHex(t: String): Int? {
    val s = t.trim().removePrefix("#")
    if (s.length != 6 && s.length != 8) return null
    return s.toLongOrNull(16)?.let { if (s.length == 6) (0xFF000000 or it).toInt() else it.toInt() }
}

// ============================================================================ apps

data class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap?)

/** Multi-select list of launchable apps. */
@Composable
fun AppPickerDialog(title: String, selected: List<String>, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var chosen by remember { mutableStateOf(selected.toSet()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != context.packageName }
                .map { ri ->
                    val icon = try {
                        ri.loadIcon(pm).toBitmap(64, 64).asImageBitmap()
                    } catch (_: Throwable) {
                        null
                    }
                    AppEntry(ri.activityInfo.packageName, ri.loadLabel(pm).toString(), icon)
                }
                .sortedWith(compareBy({ it.pkg !in selected }, { it.label.lowercase() }))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tone.surface,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text("Search") })
                Spacer(Modifier.height(8.dp))
                val list = apps
                if (list == null) {
                    Text("Loading apps…", style = MaterialTheme.typography.bodySmall)
                } else {
                    val filtered = list.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(filtered, key = { it.pkg }) { app ->
                            val on = app.pkg in chosen
                            Row(
                                Modifier.fillMaxWidth().clickable { chosen = if (on) chosen - app.pkg else chosen + app.pkg }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (app.icon != null) Image(app.icon, null, Modifier.size(32.dp))
                                else Box(Modifier.size(32.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(app.pkg, style = MaterialTheme.typography.bodySmall)
                                }
                                Checkbox(
                                    checked = on,
                                    onCheckedChange = { chosen = if (on) chosen - app.pkg else chosen + app.pkg },
                                    colors = CheckboxDefaults.colors(checkedColor = Tone.accent, checkmarkColor = Color.White),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(chosen.toList()) }) { Text("Done", style = MaterialTheme.typography.labelLarge, color = Tone.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Tone.textDim) } },
    )
}

@Composable
fun AppListRow(label: String, packages: List<String>, onClick: () -> Unit) {
    val context = LocalContext.current
    val names = remember(packages) {
        packages.map { p ->
            try {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(p, 0)).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                p
            }
        }
    }
    NavRow(label, if (names.isEmpty()) "None" else names.joinToString(), trailing = "+", onClick = onClick)
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .then(if (enabled) Modifier.candy(Tone.accent, 19.dp) else Modifier.clip(RoundedCornerShape(19.dp)).background(Tone.groove))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = if (enabled) Color.White else Tone.textDim, maxLines = 1)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .glass(16.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Tone.text, maxLines = 1)
    }
}

fun Color.argb(): Int = toArgb()
