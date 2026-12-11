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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import hollow.rukiawaabw.model.AppSettings
import hollow.rukiawaabw.model.BackgroundStyle

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

/**
 * Фон прибора:
 * - Clean: чистая матовая поверхность.
 * - DotMatrix: калиброванная микросетка точек (шаг 18dp, прозрачность 5%) как текстура корпуса прибора.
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
                Canvas(Modifier.fillMaxSize()) {
                    val step = 18.dp.toPx()
                    val r = 1.dp.toPx()
                    var y = step * 0.5f
                    while (y < size.height) {
                        var x = step * 0.5f
                        while (x < size.width) {
                            drawCircle(dotColor, radius = r, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
            }
            BackgroundStyle.TopGlow -> {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(cs.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.10f), Color.Transparent),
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
