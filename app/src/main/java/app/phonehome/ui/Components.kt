package app.phonehome.ui

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 12 or 24 hour time, as the phone is set (29 Nov 2026; his phone is 24 hour). The home
 * screen refreshes it on every minute tick. Stored times stay HH:mm; only the display changes.
 */
object Clock {
    var h24 by androidx.compose.runtime.mutableStateOf(true)
    private val H12 = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)
    private val H24 = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    fun show(t: java.time.LocalTime): String = if (h24) t.format(H24) else t.format(H12).lowercase()
    fun show(hm: String): String = runCatching { show(java.time.LocalTime.parse(hm)) }.getOrDefault(hm)
}

val Hairline get() = Active.theme.hairline
val Muted get() = Active.theme.muted
val Faint get() = Active.theme.faint

fun txt(size: TextUnit, weight: Int = 400, color: Color = Palette.Text, spacing: TextUnit = 0.sp) =
    TextStyle(fontFamily = Palette.Font, fontSize = size, fontWeight = FontWeight(weight), color = color, letterSpacing = spacing)

/** Small caps style label used for section titles. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Muted) =
    Text(text.uppercase(), modifier, style = txt(10.5.sp, 500, color, Active.theme.labelSpacing))

/** Slate wallpaper with three soft glow blobs, like the mockup. */
fun Modifier.glowBackground(theme: LauncherTheme) = this
    .background(Brush.linearGradient(listOf(Palette.Slate, Palette.SlateDeep), Offset.Zero, Offset(400f, 2400f)))
    .drawBehind {
        val spots = theme.spots.map { (x, y) -> Offset(size.width * x, size.height * y) }
        theme.glow.forEachIndexed { i, (c, a) ->
            val r = size.width * 0.75f
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), c.copy(alpha = a * 0.25f), Color.Transparent), spots[i], r), r, spots[i])
        }
    }

/** The soft rounded widget surface: gradient fill, faint outline, soft shadow. */
@Composable
fun Glass(
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    brush: Brush? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(radius)
    Box(
        modifier
            // A light ground needs only a hint of shadow; a strong one shows through the glass.
            .shadow(if (theme.light) 6.dp else 14.dp, shape, ambientColor = Color.Black.copy(alpha = if (theme.light) 0.08f else 0.35f), spotColor = Color.Black.copy(alpha = if (theme.light) 0.08f else 0.35f))
            .clip(shape)
            .background(brush ?: theme.cardBrush())
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent)))
            .border(1.dp, Hairline, shape),
        content = content,
    )
}

/** A round icon button. Done state is filled with the accent gradient and carries a check. */
@Composable
fun IconCircle(
    icon: ImageVector,
    label: String,
    done: Boolean,
    onClick: () -> Unit,
    size: Dp = 46.dp,
    filledBrush: Brush? = null,
) {
    val theme = LocalLauncherTheme.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .clip(circle())
                .then(
                    if (done || filledBrush != null) Modifier.background(filledBrush ?: theme.accentBrush)
                    else Modifier.border(1.4.dp, Palette.Text.copy(alpha = 0.32f), circle())
                )
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, Modifier.size(22.dp), tint = if (done || filledBrush != null) Palette.OnAccent else Palette.Text.copy(alpha = 0.78f))
        }
        if (done) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(17.dp).clip(circle()).background(Palette.Ink).border(1.dp, theme.accentLight, circle()),
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Check, null, Modifier.size(10.dp), tint = theme.accentLight) }
        }
    }
}

/** Ring gauge with the theme gradient. */
@Composable
fun Ring(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 4.dp, content: @Composable BoxScope.() -> Unit = {}) {
    val theme = LocalLauncherTheme.current
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            val colors = if (theme.ring.size > 1) theme.ring else listOf(theme.accent, theme.accent)
            val corner = theme.cornerMax
            if (corner != null) {
                // Square cut theme: the gauge runs along the square's edge, from top centre clockwise.
                val r = corner.toPx()
                val l = inset; val t = inset; val rt = size.width - inset; val b = size.height - inset
                val track = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width / 2, t); lineTo(rt - r, t); quadraticTo(rt, t, rt, t + r)
                    lineTo(rt, b - r); quadraticTo(rt, b, rt - r, b); lineTo(l + r, b); quadraticTo(l, b, l, b - r)
                    lineTo(l, t + r); quadraticTo(l, t, l + r, t); close()
                }
                drawPath(track, Palette.Wash.copy(alpha = 0.10f), style = Stroke(w))
                val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(track, false) }
                val part = androidx.compose.ui.graphics.Path()
                measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), part, true)
                drawPath(part, Brush.linearGradient(colors), style = Stroke(w, cap = StrokeCap.Square))
                return@Canvas
            }
            drawArc(Palette.Wash.copy(alpha = 0.10f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(
                Brush.sweepGradient(colors + colors.first()), -90f, 360f * progress.coerceIn(0f, 1f), false,
                Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** Thin progress bar. */
@Composable
fun Bar(progress: Float, modifier: Modifier = Modifier, brush: Brush? = null) {
    val theme = LocalLauncherTheme.current
    Box(modifier.clip(circle()).background(Palette.Wash.copy(alpha = 0.08f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(brush ?: theme.accentBrush))
    }
}

@Composable
fun Pressable(onClick: () -> Unit, label: String, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center, content = content)
