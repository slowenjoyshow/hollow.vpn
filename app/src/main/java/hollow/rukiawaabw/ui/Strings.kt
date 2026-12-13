package hollow.rukiawaabw.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import hollow.rukiawaabw.model.AppLanguage
import java.util.Locale

val LocalIsEnglish = staticCompositionLocalOf { false }

fun resolveIsEnglish(lang: AppLanguage): Boolean = when (lang) {
    AppLanguage.En -> true
    AppLanguage.Ru -> false
    AppLanguage.System -> Locale.getDefault().language.lowercase(Locale.US) != "ru"
}

@Composable
fun tr(ru: String, en: String): String = if (LocalIsEnglish.current) en else ru

fun trSync(isEn: Boolean, ru: String, en: String): String = if (isEn) en else ru
