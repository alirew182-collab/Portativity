package com.portativ.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.portativ.app.R
import com.portativ.app.data.model.Device
import com.portativ.app.ui.theme.Toy
import kotlin.math.abs
import kotlin.math.sqrt

/** Формы собственных векторных силуэтов (без чужих фото и логотипов). */
enum class Form { WIDE, SWITCH, VERTICAL, CLAMSHELL, DUAL, GB, PLAYDATE, SQUARE }

fun Device.form(): Form = when {
    id == "playdate" -> Form.PLAYDATE
    id.contains("3ds") || id.contains("2ds") -> Form.CLAMSHELL
    id == "ayn-thor" -> Form.DUAL
    id.contains("flip") || id.contains("-sp") -> Form.CLAMSHELL
    cat == "nintendo" -> Form.SWITCH
    id.contains("cube") || id == "powkiddy-rgb30" -> Form.SQUARE
    id in setOf("analogue-pocket", "modretro-chromatic", "trimui-brick", "miyoo-mini-plus", "retroid-pocket-classic") -> Form.GB
    id in setOf("anbernic-rg35xx-h", "anbernic-rg34xx") -> Form.WIDE
    cat == "linux" && scr.inches < 3.6 -> Form.VERTICAL
    else -> Form.WIDE
}

fun Device.shellColor(): Color = Toy.Shells[abs(id.hashCode()) % Toy.Shells.size]

/** Масштаб в единых пропорциях: размер силуэта ∝ √диагонали (8.8″ = 1.0). */
fun Device.scale(): Float = (sqrt(scr.inches / 8.8)).toFloat().coerceIn(0.45f, 1f)

@Composable
fun Silhouette(d: Device, modifier: Modifier = Modifier, proportional: Boolean = true) {
    val desc = stringResource(R.string.cd_silhouette, d.n.en)
    val shell = d.shellColor()
    val form = d.form()
    Canvas(modifier.aspectRatio(1.6f).semantics { contentDescription = desc }) {
        val s = if (proportional) d.scale() else 1f
        val w = size.width * 0.92f * s
        val h = size.height * 0.92f * s
        val left = (size.width - w) / 2; val top = (size.height - h) / 2
        drawConsole(form, Offset(left, top), Size(w, h), shell)
    }
}

private fun DrawScope.drawConsole(form: Form, o: Offset, sz: Size, shell: Color) {
    val dark = Color(0xFF1B1D24); val screen = Color(0xFF0E2A3A); val glare = Color.White.copy(alpha = 0.18f)
    val lightShell = lerp(shell, Color.White, 0.25f)
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) = drawRoundRect(c, Offset(o.x + x * sz.width, o.y + y * sz.height), Size(w * sz.width, h * sz.height), CornerRadius(r * sz.minDimension))
    fun circle(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, r * sz.minDimension, Offset(o.x + x * sz.width, o.y + y * sz.height))
    fun buttons(cx: Float, cy: Float) { val d = 0.055f; listOf(0f to -d, d to 0f, 0f to d, -d to 0f).forEach { (dx, dy) -> circle(cx + dx * 0.62f, cy + dy, 0.035f, lightShell) } }
    fun dpad(cx: Float, cy: Float) { rr(cx - 0.045f, cy - 0.016f, 0.09f, 0.032f, 0.01f, dark); rr(cx - 0.016f * 0.62f, cy - 0.07f, 0.032f * 0.62f, 0.14f, 0.01f, dark) }
    fun stick(cx: Float, cy: Float) { circle(cx, cy, 0.075f, dark); circle(cx, cy, 0.05f, Color(0xFF2E313B)) }
    when (form) {
        Form.WIDE -> {
            rr(0.02f, 0.18f, 0.96f, 0.64f, 0.16f, shell)
            rr(0.24f, 0.24f, 0.52f, 0.52f, 0.04f, dark); rr(0.26f, 0.27f, 0.48f, 0.46f, 0.02f, screen); rr(0.26f, 0.27f, 0.2f, 0.46f, 0.02f, glare)
            stick(0.12f, 0.36f); dpad(0.12f, 0.62f); buttons(0.88f, 0.38f); stick(0.88f, 0.64f)
        }
        Form.SWITCH -> {
            rr(0.02f, 0.2f, 0.17f, 0.6f, 0.08f, Toy.Shells[1]); rr(0.81f, 0.2f, 0.17f, 0.6f, 0.08f, shell)
            rr(0.18f, 0.2f, 0.64f, 0.6f, 0.03f, dark); rr(0.21f, 0.25f, 0.58f, 0.5f, 0.015f, screen); rr(0.21f, 0.25f, 0.22f, 0.5f, 0.015f, glare)
            stick(0.105f, 0.36f); dpad(0.105f, 0.6f); buttons(0.895f, 0.38f); stick(0.895f, 0.62f)
        }
        Form.VERTICAL, Form.GB -> {
            val x = 0.27f; val w = 0.46f
            rr(x, 0.04f, w, 0.92f, 0.07f, shell)
            rr(x + 0.04f, 0.09f, w - 0.08f, 0.42f, 0.04f, dark); rr(x + 0.07f, 0.13f, w - 0.14f, 0.32f, 0.01f, screen); rr(x + 0.07f, 0.13f, 0.1f, 0.32f, 0.01f, glare)
            dpad(x + 0.12f, 0.7f); buttons(x + w - 0.12f, 0.68f)
            if (form == Form.GB) { rr(x + 0.15f, 0.86f, 0.06f, 0.02f, 0.01f, dark); rr(x + 0.25f, 0.86f, 0.06f, 0.02f, 0.01f, dark) }
        }
        Form.SQUARE -> {
            rr(0.18f, 0.06f, 0.64f, 0.88f, 0.12f, shell)
            rr(0.28f, 0.11f, 0.44f, 0.44f, 0.03f, dark); rr(0.3f, 0.13f, 0.4f, 0.4f, 0.01f, screen); rr(0.3f, 0.13f, 0.12f, 0.4f, 0.01f, glare)
            dpad(0.33f, 0.7f); buttons(0.67f, 0.68f); stick(0.4f, 0.85f); stick(0.6f, 0.85f)
        }
        Form.CLAMSHELL, Form.DUAL -> {
            rr(0.2f, 0.02f, 0.6f, 0.47f, 0.06f, lightShell); rr(0.24f, 0.06f, 0.52f, 0.39f, 0.03f, dark); rr(0.27f, 0.09f, 0.46f, 0.33f, 0.01f, screen); rr(0.27f, 0.09f, 0.14f, 0.33f, 0.01f, glare)
            rr(0.2f, 0.51f, 0.6f, 0.47f, 0.06f, shell)
            if (form == Form.DUAL) { rr(0.36f, 0.56f, 0.28f, 0.34f, 0.02f, dark); rr(0.38f, 0.58f, 0.24f, 0.3f, 0.01f, screen) } else rr(0.35f, 0.56f, 0.3f, 0.3f, 0.02f, screen)
            dpad(0.27f, 0.72f); buttons(0.73f, 0.72f)
        }
        Form.PLAYDATE -> {
            rr(0.25f, 0.06f, 0.5f, 0.88f, 0.08f, Color(0xFFFFC531))
            rr(0.29f, 0.12f, 0.42f, 0.4f, 0.03f, Color(0xFFB8B5A8)); rr(0.32f, 0.16f, 0.36f, 0.32f, 0.01f, Color(0xFFDAD7C9))
            dpad(0.37f, 0.7f); circle(0.62f, 0.66f, 0.035f, dark); circle(0.68f, 0.62f, 0.035f, dark)
            rr(0.75f, 0.42f, 0.09f, 0.03f, 0.01f, Color(0xFFFFC531)); circle(0.85f, 0.435f, 0.03f, Color(0xFFFFC531))
        }
    }
}
