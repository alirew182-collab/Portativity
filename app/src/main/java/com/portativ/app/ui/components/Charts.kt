package com.portativ.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

data class ScatterPoint(val id: String, val label: String, val x: Double, val y: Double, val color: Color, val highlighted: Boolean = false)

/** «Мощность против цены»: X — цена (лог. шкала), Y — мощность 1–10. Тап по точке — выбор. */
@Composable
fun ScatterChart(points: List<ScatterPoint>, xLabel: (Double) -> String, modifier: Modifier = Modifier, onTap: (String) -> Unit = {}, description: String = "") {
    val tm = rememberTextMeasurer()
    val axis = MaterialTheme.colorScheme.outline
    val text = MaterialTheme.colorScheme.onSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val xs = points.map { it.x }.filter { it > 0 }
    val minX = (xs.minOrNull() ?: 1.0) * 0.85; val maxX = (xs.maxOrNull() ?: 2.0) * 1.15
    var layout by remember { mutableStateOf(Size.Zero) }
    val pad = 36f
    fun px(x: Double, w: Float) = pad + ((ln(x) - ln(minX)) / (ln(maxX) - ln(minX))).toFloat() * (w - pad * 2)
    fun py(y: Double, h: Float) = h - pad - ((y - 0.5) / 10.0).toFloat() * (h - pad * 2)
    Canvas(modifier.semantics { contentDescription = description }.pointerInput(points) {
        detectTapGestures { o -> points.minByOrNull { (px(it.x, layout.width) - o.x).let { d -> d * d } + (py(it.y, layout.height) - o.y).let { d -> d * d } }?.let { onTap(it.id) } }
    }) {
        layout = size
        for (lvl in 1..10) { val y = py(lvl.toDouble(), size.height); drawLine(grid, Offset(pad, y), Offset(size.width - pad, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))) }
        drawLine(axis, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), 2f)
        drawLine(axis, Offset(pad, pad), Offset(pad, size.height - pad), 2f)
        var tick = minX
        val step = (maxX / minX).let { if (it > 30) 3.0 else 2.0 }
        while (tick <= maxX) { val x = px(tick, size.width); drawLabel(tm, xLabel(tick), Offset(x - 20, size.height - pad + 6), axis); tick *= step }
        for (lvl in listOf(1, 5, 10)) drawLabel(tm, "$lvl", Offset(4f, py(lvl.toDouble(), size.height) - 14), axis)
        points.sortedBy { it.highlighted }.forEach { p ->
            val c = Offset(px(p.x, size.width), py(p.y, size.height))
            drawCircle(p.color.copy(alpha = if (p.highlighted) 1f else 0.75f), if (p.highlighted) 13f else 9f, c)
            if (p.highlighted) { drawCircle(text, 15f, c, style = Stroke(3f)); drawLabel(tm, p.label, c + Offset(14f, -34f), text) }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(tm: TextMeasurer, s: String, at: Offset, c: Color) {
    drawText(tm, s, at, style = androidx.compose.ui.text.TextStyle(color = c, fontSize = 11.sp))
}

/** История цены: линия минимума и пунктир медианы. */
@Composable
fun LineChart(values: List<Double>, median: Double?, modifier: Modifier = Modifier, description: String = "") {
    val line = MaterialTheme.colorScheme.primary
    val med = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.size < 2) return@Canvas
        val all = values + listOfNotNull(median)
        val min = all.min() * 0.97; val max = all.max() * 1.03
        fun y(v: Double) = (size.height - (v - min) / (max - min) * size.height).toFloat()
        val path = Path()
        values.forEachIndexed { i, v -> val x = i * size.width / (values.size - 1); if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v)) }
        median?.let { drawLine(med, Offset(0f, y(it)), Offset(size.width, y(it)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))) }
        drawPath(path, line, style = Stroke(5f))
        drawCircle(line, 8f, Offset(size.width, y(values.last())))
    }
}

/** Радар для сравнения: оси 0..1. */
@Composable
fun RadarChart(axes: List<String>, series: List<Pair<Color, List<Double>>>, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 * 0.72f
        val n = axes.size
        fun pt(i: Int, k: Double) = Offset(c.x + (r * k * cos(-Math.PI / 2 + 2 * Math.PI * i / n)).toFloat(), c.y + (r * k * sin(-Math.PI / 2 + 2 * Math.PI * i / n)).toFloat())
        for (ring in 1..4) { val p = Path(); for (i in 0 until n) { val o = pt(i, ring / 4.0); if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }; p.close(); drawPath(p, grid, style = Stroke(1.5f)) }
        axes.forEachIndexed { i, a -> drawLine(grid, c, pt(i, 1.0)); val o = pt(i, 1.18); val m = tm.measure(a, androidx.compose.ui.text.TextStyle(fontSize = 11.sp)); drawText(m, text, Offset(o.x - m.size.width / 2, o.y - m.size.height / 2)) }
        series.forEach { (col, vals) ->
            val p = Path(); vals.forEachIndexed { i, v -> val o = pt(i, v.coerceIn(0.05, 1.0)); if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }; p.close()
            drawPath(p, col.copy(alpha = 0.22f)); drawPath(p, col, style = Stroke(4f))
        }
    }
}
