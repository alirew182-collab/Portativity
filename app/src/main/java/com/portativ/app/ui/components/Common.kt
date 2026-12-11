package com.portativ.app.ui.components

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.*
import com.portativ.app.R
import com.portativ.app.ui.theme.LocalReduceMotion
import com.portativ.app.ui.theme.StickerText
import com.portativ.app.ui.theme.Toy

/** Строка по имени ресурса: коды тегов из данных → локализованный текст (ресурсы помечены keep). */
@SuppressLint("DiscouragedApi")
fun Context.str(name: String, vararg args: Any): String {
    val id = resources.getIdentifier(name, "string", packageName)
    return if (id == 0) name else if (args.isEmpty()) getString(id) else getString(id, *args)
}
@Composable fun str(name: String, vararg args: Any): String = LocalContext.current.str(name, *args)

/** Ценник-наклейка: жёлтый стикер, слегка повёрнут. */
@Composable
fun PriceSticker(text: String, modifier: Modifier = Modifier, angle: Float = -4f, color: Color = MaterialTheme.colorScheme.tertiaryContainer) {
    Box(
        modifier.rotate(angle).shadow(3.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(color)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(text, style = StickerText, color = Color(0xFF261A00), maxLines = 1) }
}

/** Шкала мощности как индикатор батареи: 10 сегментов, цвет от красного к зелёному. */
@Composable
fun PowerMeter(power: Int, modifier: Modifier = Modifier, height: Int = 18) {
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(if (reduce) power.toFloat() else 0f) }
    LaunchedEffect(power) { if (reduce) anim.snapTo(power.toFloat()) else anim.animateTo(power.toFloat(), spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
    val outline = MaterialTheme.colorScheme.onSurface
    val desc = stringResource(R.string.cd_power, power)
    Canvas(modifier.height(height.dp).width((height * 4.2f).dp).semantics { contentDescription = desc }) {
        val capW = size.width * 0.06f
        val bodyW = size.width - capW
        drawRoundRect(outline, Offset.Zero, Size(bodyW, size.height), CornerRadius(4.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        drawRoundRect(outline, Offset(bodyW, size.height * 0.3f), Size(capW, size.height * 0.4f), CornerRadius(2.dp.toPx()))
        val pad = 2.5.dp.toPx(); val gap = 1.5.dp.toPx()
        val segW = (bodyW - pad * 2 - gap * 9) / 10
        for (i in 0 until 10) {
            val fill = (anim.value - i).coerceIn(0f, 1f)
            if (fill <= 0f) continue
            val c = lerp(Color(0xFFE53935), Color(0xFF43A047), i / 9f).let { if (i in 3..6) lerp(it, Toy.Sun, 0.35f) else it }
            drawRoundRect(c.copy(alpha = fill), Offset(pad + i * (segW + gap), pad), Size(segW, size.height - pad * 2), CornerRadius(1.5.dp.toPx()))
        }
    }
}

/** Оценка платформы 2/1/0 точкой. */
@Composable
fun ScoreDot(score: Int, modifier: Modifier = Modifier) {
    val c = when (score) { 2 -> Color(0xFF2EB67D); 1 -> Toy.Sun; else -> MaterialTheme.colorScheme.outlineVariant }
    Box(modifier.size(14.dp).clip(CircleShape).background(c).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondaryContainer, onColor: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Text(text, modifier.clip(CircleShape).background(color).padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = onColor, maxLines = 1)
}

/** Скелетон с мерцанием. */
@Composable
fun Skeleton(modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "sk")
    val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "x")
    val base = MaterialTheme.colorScheme.surfaceVariant
    val hi = MaterialTheme.colorScheme.surface
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(
        if (reduce) Brush.linearGradient(listOf(base, base)) else Brush.linearGradient(listOf(base, hi, base), start = Offset(x * 1200 - 400, 0f), end = Offset(x * 1200, 300f))
    ))
}

/** Пустое состояние с собственной Lottie-анимацией. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, anim: Int = R.raw.empty) {
    val reduce = LocalReduceMotion.current
    val comp by rememberLottieComposition(LottieCompositionSpec.RawRes(anim))
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LottieAnimation(comp, iterations = if (reduce) 1 else LottieConstants.IterateForever, isPlaying = !reduce, modifier = Modifier.size(140.dp))
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InfoBanner(text: String, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
