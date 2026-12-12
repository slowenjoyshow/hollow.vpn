package hollow.rukiawaabw.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Авторский набор геометрических векторных иконок hollow.vpn.
 * Единая толщина штриха 1.9dp, промышленная геометрия в духе мотива «Полый портал».
 */
object HollowIcons {
    private val StrokeBrush = SolidColor(Color.Black)

    private inline fun icon(
        name: String,
        crossinline block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx, cy - r)
        arcToRelative(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, 0f, r * 2f)
        arcToRelative(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, 0f, -r * 2f)
        close()
    }

    private fun ImageVector.Builder.strokePath(
        width: Float = 1.9f,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = StrokeBrush,
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.fillPath(
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = StrokeBrush,
            pathBuilder = block,
        )
    }

    /** Главный фирменный знак: архитектурная Hollow Prism (две разомкнутые грани + ядро). */
    val Portal: ImageVector by lazy {
        icon("Portal") {
            fillPath {
                moveTo(12f, 2.5f); lineTo(19.5f, 10f); lineTo(16.4f, 10f); lineTo(12f, 5.6f)
                lineTo(5.6f, 12f); lineTo(10f, 16.4f); lineTo(10f, 19.5f); lineTo(2.5f, 12f); close()
                moveTo(12f, 21.5f); lineTo(4.5f, 14f); lineTo(7.6f, 14f); lineTo(12f, 18.4f)
                lineTo(18.4f, 12f); lineTo(14f, 7.6f); lineTo(14f, 4.5f); lineTo(21.5f, 12f); close()
                moveTo(12f, 8.7f); lineTo(15.3f, 12f); lineTo(12f, 15.3f); lineTo(8.7f, 12f); close()
            }
        }
    }

    /** Вкладка «Серверы»: два юнита серверной стойки с индикаторами (не путается со слайдерами настроек). */
    val Nodes: ImageVector by lazy {
        icon("Nodes") {
            strokePath {
                moveTo(4f, 4.5f); lineTo(20f, 4.5f); lineTo(20f, 10.5f); lineTo(4f, 10.5f); close()
                moveTo(4f, 13.5f); lineTo(20f, 13.5f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
                moveTo(12f, 7.5f); lineTo(16.8f, 7.5f)
                moveTo(12f, 16.5f); lineTo(16.8f, 16.5f)
            }
            fillPath {
                circle(7.6f, 7.5f, 1.25f)
                circle(7.6f, 16.5f, 1.25f)
            }
        }
    }

    /** Вкладка «Настройки»: три калиброванных регулятора прибора. */
    val Sliders: ImageVector by lazy {
        icon("Sliders") {
            strokePath {
                moveTo(5f, 4f); lineTo(5f, 20f)
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(19f, 4f); lineTo(19f, 20f)
                moveTo(3f, 9f); lineTo(7f, 9f)
                moveTo(10f, 15f); lineTo(14f, 15f)
                moveTo(17f, 8f); lineTo(21f, 8f)
            }
        }
    }

    /** Замер пинга / пульс сигнала. */
    val Pulse: ImageVector by lazy {
        icon("Pulse") {
            strokePath {
                moveTo(3f, 12f)
                lineTo(7f, 12f)
                lineTo(9.5f, 6f)
                lineTo(13.5f, 18f)
                lineTo(16.5f, 12f)
                lineTo(21f, 12f)
            }
        }
    }

    /** Автовыбор лучшего сервера: прицел-компас. */
    val Target: ImageVector by lazy {
        icon("Target") {
            strokePath {
                circle(12f, 12f, 8f)
                moveTo(12f, 2f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 22f)
                moveTo(2f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(22f, 12f)
            }
            fillPath {
                circle(12f, 12f, 1.8f)
            }
        }
    }

    /** Обновление подписок. */
    val Sync: ImageVector by lazy {
        icon("Sync") {
            strokePath {
                moveTo(19.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, false, true, 6.2f, 16.8f)
                moveTo(4.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, false, true, 17.8f, 7.2f)
                moveTo(18f, 4f); lineTo(18f, 7.8f); lineTo(14.2f, 7.8f)
                moveTo(6f, 20f); lineTo(6f, 16.2f); lineTo(9.8f, 16.2f)
            }
        }
    }

    /** Плюс / добавить. */
    val Plus: ImageVector by lazy {
        icon("Plus") {
            strokePath(2.1f) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    /** Поиск. */
    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                circle(10.5f, 10.5f, 6.5f)
                moveTo(15.5f, 15.5f); lineTo(20f, 20f)
            }
        }
    }

    /** Избранное (заполненное). */
    val StarFilled: ImageVector by lazy {
        icon("StarFilled") {
            fillPath {
                moveTo(12f, 3.2f)
                lineTo(14.7f, 8.7f)
                lineTo(20.8f, 9.6f)
                lineTo(16.4f, 13.8f)
                lineTo(17.4f, 19.9f)
                lineTo(12f, 17f)
                lineTo(6.6f, 19.9f)
                lineTo(7.6f, 13.8f)
                lineTo(3.2f, 9.6f)
                lineTo(9.3f, 8.7f)
                close()
            }
        }
    }

    /** Избранное (контур). */
    val StarOutline: ImageVector by lazy {
        icon("StarOutline") {
            strokePath(1.8f) {
                moveTo(12f, 3.5f)
                lineTo(14.6f, 8.8f)
                lineTo(20.4f, 9.6f)
                lineTo(16.2f, 13.7f)
                lineTo(17.2f, 19.5f)
                lineTo(12f, 16.7f)
                lineTo(6.8f, 19.5f)
                lineTo(7.8f, 13.7f)
                lineTo(3.6f, 9.6f)
                lineTo(9.4f, 8.8f)
                close()
            }
        }
    }

    /** Копировать. */
    val Copy: ImageVector by lazy {
        icon("Copy") {
            strokePath {
                moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 19f); lineTo(9f, 19f); close()
                moveTo(5f, 15f); lineTo(5f, 5f); lineTo(15f, 5f)
            }
        }
    }

    /** Удалить. */
    val Trash: ImageVector by lazy {
        icon("Trash") {
            strokePath {
                moveTo(4f, 6.5f); lineTo(20f, 6.5f)
                moveTo(9.5f, 4f); lineTo(14.5f, 4f)
                moveTo(6.5f, 6.5f); lineTo(7.5f, 19.5f); lineTo(16.5f, 19.5f); lineTo(17.5f, 6.5f)
                moveTo(10f, 10.5f); lineTo(10f, 16f)
                moveTo(14f, 10.5f); lineTo(14f, 16f)
            }
        }
    }

    /** Редактировать / переименовать. */
    val Edit: ImageVector by lazy {
        icon("Edit") {
            strokePath {
                moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19f, 8.5f); lineTo(15.5f, 5f); lineTo(5f, 15.5f); close()
                moveTo(13.5f, 7f); lineTo(17f, 10.5f)
            }
        }
    }

    /** Журнал событий / диагностика. */
    val Log: ImageVector by lazy {
        icon("Log") {
            strokePath {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
                moveTo(7.5f, 9.5f); lineTo(10.5f, 12f); lineTo(7.5f, 14.5f)
                moveTo(12.5f, 14.5f); lineTo(16.5f, 14.5f)
            }
        }
    }

    /** Проверка внешнего IP / сеть. */
    val Globe: ImageVector by lazy {
        icon("Globe") {
            strokePath {
                circle(12f, 12f, 8.5f)
                moveTo(3.8f, 12f); lineTo(20.2f, 12f)
                moveTo(12f, 3.5f); curveTo(14.8f, 6.5f, 14.8f, 17.5f, 12f, 20.5f)
                moveTo(12f, 3.5f); curveTo(9.2f, 6.5f, 9.2f, 17.5f, 12f, 20.5f)
            }
        }
    }

    /** Стрелка загрузки (вниз). */
    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            strokePath(2f) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(6.5f, 13.5f); lineTo(12f, 19f); lineTo(17.5f, 13.5f)
            }
        }
    }

    /** Стрелка отдачи (вверх). */
    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            strokePath(2f) {
                moveTo(12f, 19f); lineTo(12f, 5f)
                moveTo(6.5f, 10.5f); lineTo(12f, 5f); lineTo(17.5f, 10.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath {
                moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            strokePath {
                moveTo(6f, 9.5f); lineTo(12f, 15.5f); lineTo(18f, 9.5f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        icon("ChevronUp") {
            strokePath {
                moveTo(6f, 14.5f); lineTo(12f, 8.5f); lineTo(18f, 14.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val More: ImageVector by lazy {
        icon("More") {
            fillPath {
                circle(12f, 6.8f, 1.6f)
                circle(12f, 12f, 1.6f)
                circle(12f, 17.2f, 1.6f)
            }
        }
    }

    val FileImport: ImageVector by lazy {
        icon("FileImport") {
            strokePath {
                moveTo(6f, 3.5f); lineTo(14f, 3.5f); lineTo(18.5f, 8f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                moveTo(14f, 3.5f); lineTo(14f, 8f); lineTo(18.5f, 8f)
                moveTo(12f, 16.5f); lineTo(12f, 11f)
                moveTo(9.5f, 13.5f); lineTo(12f, 11f); lineTo(14.5f, 13.5f)
            }
        }
    }

    val LinkClip: ImageVector by lazy {
        icon("LinkClip") {
            strokePath {
                moveTo(9.5f, 14.5f); lineTo(14.5f, 9.5f)
                moveTo(11f, 6.5f); lineTo(13.2f, 4.3f)
                arcTo(3.5f, 3.5f, 0f, false, true, 18.2f, 9.3f)
                lineTo(16f, 11.5f)
                moveTo(13f, 17.5f); lineTo(10.8f, 19.7f)
                arcTo(3.5f, 3.5f, 0f, false, true, 5.8f, 14.7f)
                lineTo(8f, 12.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath(2.2f) {
                moveTo(5f, 12.5f); lineTo(9.8f, 17.2f); lineTo(19f, 7.5f)
            }
        }
    }

    val Alert: ImageVector by lazy {
        icon("Alert") {
            strokePath {
                moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
                moveTo(12f, 10f); lineTo(12f, 14f)
            }
            fillPath {
                circle(12f, 17.3f, 1.1f)
            }
        }
    }

    val AppsSplit: ImageVector by lazy {
        icon("AppsSplit") {
            strokePath {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 17f); lineTo(20f, 17f)
                moveTo(17f, 14f); lineTo(17f, 20f)
            }
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            strokePath {
                moveTo(4.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, true, true, 6.7f, 17.3f)
                moveTo(4.5f, 7.5f); lineTo(4.5f, 12f); lineTo(9f, 12f)
                moveTo(12f, 8f); lineTo(12f, 12.5f); lineTo(15.2f, 14.2f)
            }
        }
    }

    /** Протокол VLESS: направленный вектор канала. */
    val ProtoVless: ImageVector by lazy {
        icon("ProtoVless") {
            strokePath {
                moveTo(5f, 6f); lineTo(12f, 19f); lineTo(19f, 6f)
                moveTo(9f, 6f); lineTo(12f, 11.5f); lineTo(15f, 6f)
            }
        }
    }

    /** Протокол VMess: двойная волна маршрута. */
    val ProtoVmess: ImageVector by lazy {
        icon("ProtoVmess") {
            strokePath {
                moveTo(4f, 8f); lineTo(9f, 16f); lineTo(12f, 11f); lineTo(15f, 16f); lineTo(20f, 8f)
            }
        }
    }

    /** Протокол AmneziaWG: защищённый ключ-узел. */
    val ProtoAwg: ImageVector by lazy {
        icon("ProtoAwg") {
            strokePath {
                circle(8.5f, 15.5f, 4f)
                moveTo(11.3f, 12.7f); lineTo(19.5f, 4.5f)
                moveTo(16.5f, 7.5f); lineTo(19f, 10f)
                moveTo(14f, 10f); lineTo(16.2f, 12.2f)
            }
        }
    }

    /** Протокол Xray JSON: скобки конфигурации. */
    val ProtoXray: ImageVector by lazy {
        icon("ProtoXray") {
            strokePath {
                moveTo(8.5f, 6f); lineTo(4f, 12f); lineTo(8.5f, 18f)
                moveTo(15.5f, 6f); lineTo(20f, 12f); lineTo(15.5f, 18f)
                moveTo(13.2f, 5.5f); lineTo(10.8f, 18.5f)
            }
        }
    }

    /** Протокол SOCKS5: прямой прокси-мост. */
    val ProtoSocks: ImageVector by lazy {
        icon("ProtoSocks") {
            strokePath {
                moveTo(4f, 8f); lineTo(17f, 8f)
                moveTo(14f, 5f); lineTo(17f, 8f); lineTo(14f, 11f)
                moveTo(20f, 16f); lineTo(7f, 16f)
                moveTo(10f, 13f); lineTo(7f, 16f); lineTo(10f, 19f)
            }
        }
    }

    /** QR-код (генератор и сканер). */
    val QrCode: ImageVector by lazy {
        icon("QrCode") {
            strokePath {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 14f); lineTo(17f, 14f); lineTo(17f, 17f)
                moveTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f)
            }
        }
    }

    /** Тест пропускной способности (спидометр-шкала). */
    val Gauge: ImageVector by lazy {
        icon("Gauge") {
            strokePath {
                moveTo(4.9f, 17f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.1f, 17f)
                moveTo(12f, 14f); lineTo(16.2f, 9.2f)
            }
            fillPath {
                circle(12f, 14.5f, 1.5f)
            }
        }
    }

    /** Маршрутизация (разветвление пути). */
    val Route: ImageVector by lazy {
        icon("Route") {
            strokePath {
                moveTo(5f, 19f); lineTo(5f, 12f); curveTo(5f, 9f, 8f, 8f, 12f, 8f); lineTo(19f, 8f)
                moveTo(16f, 5f); lineTo(19f, 8f); lineTo(16f, 11f)
                moveTo(12f, 8f); curveTo(12f, 13f, 14f, 16f, 19f, 16f)
                moveTo(16.5f, 13.5f); lineTo(19f, 16f); lineTo(16.5f, 18.5f)
            }
        }
    }

    /** Светлая тема (солнце). */
    val Sun: ImageVector by lazy {
        icon("Sun") {
            strokePath {
                circle(12f, 12f, 4f)
                moveTo(12f, 3f); lineTo(12f, 5.2f)
                moveTo(12f, 18.8f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5.2f, 12f)
                moveTo(18.8f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
            }
        }
    }

    /** Тёмная тема (полумесяц). */
    val Moon: ImageVector by lazy {
        icon("Moon") {
            strokePath {
                moveTo(19.5f, 14.5f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 4.5f)
                arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19.5f, 14.5f)
                close()
            }
        }
    }
}
