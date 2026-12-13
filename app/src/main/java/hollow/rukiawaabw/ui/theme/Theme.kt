package hollow.rukiawaabw.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hollow.rukiawaabw.model.Accent
import hollow.rukiawaabw.model.AppSettings
import hollow.rukiawaabw.model.ThemeMode
import kotlin.math.abs

/** Дополнительные семантические токены тактильного прибора (статусы, границы, телеметрия). */
@Immutable
data class HollowTokens(
    val isDark: Boolean,
    val hairline: Color,
    val hairlineStrong: Color,
    val signalOk: Color,
    val signalOkContainer: Color,
    val onSignalOkContainer: Color,
    val signalWarn: Color,
    val signalWarnContainer: Color,
    val onSignalWarnContainer: Color,
    val signalBad: Color,
    val signalBadContainer: Color,
    val onSignalBadContainer: Color,
    val dotMatrix: Color,
)

val LocalHollowTokens = staticCompositionLocalOf {
    HollowTokens(
        isDark = true,
        hairline = Color(0xFF26262C),
        hairlineStrong = Color(0xFF3A3A44),
        signalOk = Color(0xFF2DD48F),
        signalOkContainer = Color(0xFF102B20),
        onSignalOkContainer = Color(0xFF9DF0C8),
        signalWarn = Color(0xFFEAB308),
        signalWarnContainer = Color(0xFF332607),
        onSignalWarnContainer = Color(0xFFFDE08D),
        signalBad = Color(0xFFF25C69),
        signalBadContainer = Color(0xFF3A1218),
        onSignalBadContainer = Color(0xFFFFB8BE),
        dotMatrix = Color(0x0DFFFFFF),
    )
}

/** Моноширинный стиль с табличными цифрами (tnum) исключительно для числовой телеметрии. */
val TelemetryMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)

private val BaseTypography = Typography()
private val AppTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = BaseTypography.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.7).sp,
    ),
    headlineMedium = BaseTypography.headlineMedium.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = BaseTypography.headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = BaseTypography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = BaseTypography.titleMedium.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = BaseTypography.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    bodyMedium = BaseTypography.bodyMedium.copy(
        lineHeight = 20.sp,
    ),
    labelLarge = BaseTypography.labelLarge.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = BaseTypography.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = BaseTypography.labelSmall.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
    ),
)

/** Ключевой цвет каждой авторской темы. */
val Accent.seed: Color
    get() = when (this) {
        Accent.Hollow -> Color(0xFFE6324B)
        Accent.Signal -> Color(0xFFF05A28)
        Accent.Phosphor -> Color(0xFF1DB97E)
        Accent.Cobalt -> Color(0xFF3E7BFA)
        Accent.Brass -> Color(0xFFD99B26)
        Accent.Acid -> Color(0xFFA3E635)
        Accent.Glacier -> Color(0xFF38BDF8)
        Accent.Mono -> Color(0xFF71717A)
        Accent.Dynamic -> Color(0xFFE6324B)
        Accent.Custom -> Color(0xFFE6324B)
    }

val Accent.swatch: Color get() = seed

fun hueSeed(hue: Float): Color = Color.hsv(((hue % 360f) + 360f) % 360f, 0.78f, 0.92f)

private fun buildInstrumentScheme(
    darkAccent: Color,
    onDarkAccent: Color,
    darkAccentContainer: Color,
    onDarkAccentContainer: Color,
    lightAccent: Color,
    onLightAccent: Color,
    lightAccentContainer: Color,
    onLightAccentContainer: Color,
    secondaryDark: Color,
    secondaryLight: Color,
    dark: Boolean,
): ColorScheme = if (dark) {
    darkColorScheme(
        primary = darkAccent,
        onPrimary = onDarkAccent,
        primaryContainer = darkAccentContainer,
        onPrimaryContainer = onDarkAccentContainer,
        inversePrimary = lightAccent,
        secondary = secondaryDark,
        onSecondary = Color(0xFF121216),
        secondaryContainer = Color(0xFF23242B),
        onSecondaryContainer = Color(0xFFE8E8EE),
        tertiary = secondaryDark,
        onTertiary = Color(0xFF121216),
        tertiaryContainer = Color(0xFF1D222B),
        onTertiaryContainer = Color(0xFFD5DCE8),
        background = Color(0xFF0E0E11),
        onBackground = Color(0xFFF2F2F5),
        surface = Color(0xFF0E0E11),
        onSurface = Color(0xFFF2F2F5),
        surfaceVariant = Color(0xFF222228),
        onSurfaceVariant = Color(0xFFA6A6B3),
        surfaceTint = darkAccent,
        inverseSurface = Color(0xFFF2F2F5),
        inverseOnSurface = Color(0xFF141418),
        error = Color(0xFFFF6B7A),
        onError = Color(0xFF3F000A),
        errorContainer = Color(0xFF3C1219),
        onErrorContainer = Color(0xFFFFD6DA),
        outline = Color(0xFF42424E),
        outlineVariant = Color(0xFF25252C),
        scrim = Color.Black,
        surfaceBright = Color(0xFF282830),
        surfaceDim = Color(0xFF0A0A0D),
        surfaceContainerLowest = Color(0xFF09090B),
        surfaceContainerLow = Color(0xFF131317),
        surfaceContainer = Color(0xFF18181D),
        surfaceContainerHigh = Color(0xFF1F1F26),
        surfaceContainerHighest = Color(0xFF282831),
    )
} else {
    lightColorScheme(
        primary = lightAccent,
        onPrimary = onLightAccent,
        primaryContainer = lightAccentContainer,
        onPrimaryContainer = onLightAccentContainer,
        inversePrimary = darkAccent,
        secondary = secondaryLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE7E5E0),
        onSecondaryContainer = Color(0xFF1B1B1F),
        tertiary = secondaryLight,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE2E6EE),
        onTertiaryContainer = Color(0xFF192130),
        background = Color(0xFFF4F2EE),
        onBackground = Color(0xFF141417),
        surface = Color(0xFFF4F2EE),
        onSurface = Color(0xFF141417),
        surfaceVariant = Color(0xFFE7E4DE),
        onSurfaceVariant = Color(0xFF55555F),
        surfaceTint = lightAccent,
        inverseSurface = Color(0xFF1B1B20),
        inverseOnSurface = Color(0xFFF4F2EE),
        error = Color(0xFFBA1A2A),
        onError = Color.White,
        errorContainer = Color(0xFFFCE2E5),
        onErrorContainer = Color(0xFF4E0810),
        outline = Color(0xFF8B8983),
        outlineVariant = Color(0xFFDAD6CE),
        scrim = Color.Black,
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFE5E2DC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFAF9F6),
        surfaceContainer = Color(0xFFFDFCFA),
        surfaceContainerHigh = Color(0xFFEEECE7),
        surfaceContainerHighest = Color(0xFFE4E1DA),
    )
}

private fun tone(hue: Float, sat: Float, tone: Int): Color {
    val l = tone / 100f
    val edge = abs(2f * l - 1f)
    val s = (sat * (1f - 0.5f * edge * edge)).coerceIn(0f, 1f)
    return Color.hsl(((hue % 360f) + 360f) % 360f, s, l)
}

private fun customInstrumentScheme(hue: Float, dark: Boolean): ColorScheme {
    val h = ((hue % 360f) + 360f) % 360f
    return buildInstrumentScheme(
        darkAccent = tone(h, 0.80f, 62),
        onDarkAccent = Color(0xFF0E0E11),
        darkAccentContainer = tone(h, 0.65f, 18),
        onDarkAccentContainer = tone(h, 0.70f, 92),
        lightAccent = tone(h, 0.78f, 40),
        onLightAccent = Color.White,
        lightAccentContainer = tone(h, 0.60f, 92),
        onLightAccentContainer = tone(h, 0.75f, 18),
        secondaryDark = tone((h + 200f) % 360f, 0.45f, 70),
        secondaryLight = tone((h + 200f) % 360f, 0.50f, 40),
        dark = dark,
    )
}

private fun curatedScheme(accent: Accent, dark: Boolean, customHue: Float): ColorScheme = when (accent) {
    Accent.Hollow -> buildInstrumentScheme(
        darkAccent = Color(0xFFF23D57),
        onDarkAccent = Color(0xFFFFFFFF),
        darkAccentContainer = Color(0xFF331118),
        onDarkAccentContainer = Color(0xFFFFD6DC),
        lightAccent = Color(0xFFC21D38),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFFCE2E6),
        onLightAccentContainer = Color(0xFF4D0614),
        secondaryDark = Color(0xFF5FA8D3),
        secondaryLight = Color(0xFF245C80),
        dark = dark,
    )
    Accent.Signal -> buildInstrumentScheme(
        darkAccent = Color(0xFFFF6B35),
        onDarkAccent = Color(0xFF140802),
        darkAccentContainer = Color(0xFF34180D),
        onDarkAccentContainer = Color(0xFFFFDCCF),
        lightAccent = Color(0xFFC94112),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFFDE6DC),
        onLightAccentContainer = Color(0xFF4B1402),
        secondaryDark = Color(0xFF7CB7C4),
        secondaryLight = Color(0xFF28606E),
        dark = dark,
    )
    Accent.Phosphor -> buildInstrumentScheme(
        darkAccent = Color(0xFF2DD48F),
        onDarkAccent = Color(0xFF041F13),
        darkAccentContainer = Color(0xFF0E2B1F),
        onDarkAccentContainer = Color(0xFFC0F8DF),
        lightAccent = Color(0xFF0E8056),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFD8F5E8),
        onLightAccentContainer = Color(0xFF03301F),
        secondaryDark = Color(0xFF6AB0F3),
        secondaryLight = Color(0xFF245B91),
        dark = dark,
    )
    Accent.Cobalt -> buildInstrumentScheme(
        darkAccent = Color(0xFF5A93FF),
        onDarkAccent = Color(0xFF051330),
        darkAccentContainer = Color(0xFF11203D),
        onDarkAccentContainer = Color(0xFFD6E4FF),
        lightAccent = Color(0xFF1E56D9),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFDFE9FF),
        onLightAccentContainer = Color(0xFF071E54),
        secondaryDark = Color(0xFF4ECDC4),
        secondaryLight = Color(0xFF166963),
        dark = dark,
    )
    Accent.Brass -> buildInstrumentScheme(
        darkAccent = Color(0xFFEAB338),
        onDarkAccent = Color(0xFF1E1400),
        darkAccentContainer = Color(0xFF312409),
        onDarkAccentContainer = Color(0xFFFCE8B8),
        lightAccent = Color(0xFF9A6605),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFFAEDCE),
        onLightAccentContainer = Color(0xFF3A2400),
        secondaryDark = Color(0xFF7FA9C9),
        secondaryLight = Color(0xFF2F5878),
        dark = dark,
    )
    Accent.Acid -> buildInstrumentScheme(
        darkAccent = Color(0xFFA3E635),
        onDarkAccent = Color(0xFF101C00),
        darkAccentContainer = Color(0xFF213008),
        onDarkAccentContainer = Color(0xFFE2F9B8),
        lightAccent = Color(0xFF4D7C0F),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFE5F6C7),
        onLightAccentContainer = Color(0xFF1A2E05),
        secondaryDark = Color(0xFF5EEAD4),
        secondaryLight = Color(0xFF0F766E),
        dark = dark,
    )
    Accent.Glacier -> buildInstrumentScheme(
        darkAccent = Color(0xFF38BDF8),
        onDarkAccent = Color(0xFF021C29),
        darkAccentContainer = Color(0xFF0B2738),
        onDarkAccentContainer = Color(0xFFC8ECFE),
        lightAccent = Color(0xFF0369A1),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFD6EFFC),
        onLightAccentContainer = Color(0xFF082F49),
        secondaryDark = Color(0xFF94A3B8),
        secondaryLight = Color(0xFF475569),
        dark = dark,
    )
    Accent.Mono -> buildInstrumentScheme(
        darkAccent = Color(0xFFF2F2F5),
        onDarkAccent = Color(0xFF0E0E11),
        darkAccentContainer = Color(0xFF26262D),
        onDarkAccentContainer = Color(0xFFF2F2F5),
        lightAccent = Color(0xFF18181C),
        onLightAccent = Color(0xFFFFFFFF),
        lightAccentContainer = Color(0xFFE4E2DC),
        onLightAccentContainer = Color(0xFF141417),
        secondaryDark = Color(0xFFA0A0AE),
        secondaryLight = Color(0xFF52525E),
        dark = dark,
    )
    Accent.Custom -> customInstrumentScheme(customHue, dark)
    Accent.Dynamic -> curatedScheme(Accent.Hollow, dark, customHue)
}

private fun ColorScheme.asAmoled(): ColorScheme {
    fun d(c: Color, f: Float) = lerp(c, Color.Black, f)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = d(surfaceContainerLow, 0.65f),
        surfaceContainer = d(surfaceContainer, 0.55f),
        surfaceContainerHigh = d(surfaceContainerHigh, 0.45f),
        surfaceContainerHighest = d(surfaceContainerHighest, 0.35f),
        outlineVariant = Color(0xFF1F1F24),
    )
}

/** Иерархия скруглений прибора: строгие контролируемые радиусы без тотальных «таблеток». */
private fun shapesFor(scale: Float): Shapes {
    val s = scale.coerceIn(0.4f, 1.5f)
    fun r(dp: Int) = RoundedCornerShape((dp * s).dp)
    return Shapes(
        extraSmall = r(4),
        small = r(8),
        medium = r(12),
        large = r(16),
        extraLarge = r(22),
    )
}

@Composable
fun HollowTheme(settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }
    val ctx = LocalContext.current
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var scheme = when {
        settings.accent == Accent.Dynamic && dynamicAvailable ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        else -> curatedScheme(settings.accent, dark, settings.customHue)
    }
    if (dark && settings.amoled) scheme = scheme.asAmoled()

    val tokens = if (dark) {
        HollowTokens(
            isDark = true,
            hairline = scheme.outlineVariant,
            hairlineStrong = scheme.outline,
            signalOk = Color(0xFF2DD48F),
            signalOkContainer = Color(0xFF102A20),
            onSignalOkContainer = Color(0xFFA6F4CE),
            signalWarn = Color(0xFFEAB338),
            signalWarnContainer = Color(0xFF312408),
            onSignalWarnContainer = Color(0xFFFDE49C),
            signalBad = Color(0xFFFF6B7A),
            signalBadContainer = Color(0xFF3A1219),
            onSignalBadContainer = Color(0xFFFFCCD1),
            dotMatrix = Color(0x0DFFFFFF),
        )
    } else {
        HollowTokens(
            isDark = false,
            hairline = scheme.outlineVariant,
            hairlineStrong = scheme.outline,
            signalOk = Color(0xFF0E8056),
            signalOkContainer = Color(0xFFD7F4E7),
            onSignalOkContainer = Color(0xFF063B27),
            signalWarn = Color(0xFF9A6605),
            signalWarnContainer = Color(0xFFFAEDCE),
            onSignalWarnContainer = Color(0xFF422A00),
            signalBad = Color(0xFFBA1A2A),
            signalBadContainer = Color(0xFFFCE2E5),
            onSignalBadContainer = Color(0xFF5A0812),
            dotMatrix = Color(0x0F000000),
        )
    }

    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale),
        LocalHollowTokens provides tokens,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = shapesFor(settings.cornerScale),
            content = content,
        )
    }
}
