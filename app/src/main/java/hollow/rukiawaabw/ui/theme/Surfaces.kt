package hollow.rukiawaabw.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import hollow.rukiawaabw.model.AppSettings
import hollow.rukiawaabw.model.BackgroundStyle

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

/**
 * Фон прибора:
 * - Clean: чистая матовая поверхность.
 * - DotMatrix: калиброванная микросетка точек, кэшированная через drawWithCache и рисуемая за 1 GPU-вызов drawPoints.
 * - TopGlow: деликатный верхний акцентный засвет для выделения зоны статуса.
 */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val style = LocalAppSettings.current.bgStyle

    Box(Modifier.fillMaxSize().background(cs.background)) {
        when (style) {
            BackgroundStyle.Clean -> Unit
            BackgroundStyle.DotMatrix -> {
                val dotColor = tokens.dotMatrix
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val step = 18.dp.toPx()
                            val strokeW = 2.dp.toPx()
                            val pts = ArrayList<Offset>(((size.width / step).toInt() + 1) * ((size.height / step).toInt() + 1))
                            var y = step * 0.5f
                            while (y < size.height) {
                                var x = step * 0.5f
                                while (x < size.width) {
                                    pts.add(Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                            onDrawBehind {
                                drawPoints(
                                    points = pts,
                                    pointMode = PointMode.Points,
                                    color = dotColor,
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                )
            }
            BackgroundStyle.Scanlines -> {
                val lineColor = tokens.dotMatrix
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val step = 12.dp.toPx()
                            val strokeW = 1.dp.toPx()
                            val pts = ArrayList<Offset>(((size.height / step).toInt() + 1) * 2)
                            var y = step * 0.5f
                            while (y < size.height) {
                                pts.add(Offset(0f, y))
                                pts.add(Offset(size.width, y))
                                y += step
                            }
                            onDrawBehind {
                                drawPoints(
                                    points = pts,
                                    pointMode = PointMode.Lines,
                                    color = lineColor,
                                    strokeWidth = strokeW,
                                )
                            }
                        }
                )
            }
            BackgroundStyle.TopGlow -> {
                val glowColor = cs.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.10f)
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.95f,
                        )
                    )
                }
            }
        }
        content()
    }
}

/** Тактильная панель с чётким контуром 1dp без размытия и лишних теней. */
@Composable
fun Modifier.panel(
    shape: Shape = MaterialTheme.shapes.large,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = LocalHollowTokens.current.hairline,
): Modifier = this
    .clip(shape)
    .background(container, shape)
    .border(BorderStroke(1.dp, borderColor), shape)
