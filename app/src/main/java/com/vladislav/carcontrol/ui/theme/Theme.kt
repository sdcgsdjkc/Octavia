package com.vladislav.carcontrol.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** Базовые цвета пресета для одной из тем (тёмной или светлой). */
data class Palette(val background: Color, val card: Color, val cardRaised: Color, val accent: Color, val glow: Color)

private fun rgb(r: Int, g: Int, b: Int) = Color(r, g, b)

/**
 * Семь структурно разных дизайнов главного экрана. Данные, логика и экраны общие —
 * различаются только визуальные компоненты (см. ui/design). Каждый объявляет, какие темы поддерживает.
 */
enum class DesignStyle(
    val title: String,
    val description: String,
    val dark: Palette?,
    val light: Palette?,
    /** Варианты акцента, если дизайн их предлагает (первый — по умолчанию). */
    val accents: List<Color>,
    /** Цвет основного текста в тёмной теме (у «Приборной панели» — тёплый белый, как подсветка приборов). */
    val darkInk: Color = Color.White,
    val lightInk: Color = Color(0xFF16171A),
) {
    GRAPHITE("Графит", "Стеклянные карточки, янтарь, тонкие крупные цифры",
        Palette(rgb(16, 17, 19), rgb(27, 28, 31), rgb(36, 37, 41), rgb(255, 180, 80), rgb(255, 170, 80)),
        Palette(rgb(242, 241, 238), Color.White, rgb(247, 246, 243), rgb(255, 180, 80), rgb(255, 170, 80)),
        listOf(rgb(255, 180, 80), rgb(92, 209, 143), rgb(61, 139, 255), rgb(196, 174, 140), rgb(255, 92, 122))),
    DASHBOARD("Приборная панель", "Металл, круглые стрелочные приборы, кнопка-брелок",
        Palette(rgb(18, 19, 22), rgb(30, 32, 36), rgb(42, 45, 50), rgb(255, 154, 60), rgb(255, 138, 42)), null,
        listOf(rgb(255, 154, 60), rgb(255, 214, 150), rgb(120, 200, 255)), darkInk = rgb(243, 237, 226)),
    MINIMAL("Минимал", "Много воздуха, большая машина, без карточек",
        Palette(rgb(14, 14, 16), rgb(14, 14, 16), rgb(28, 28, 30), rgb(62, 106, 225), rgb(62, 106, 225)),
        Palette(rgb(245, 245, 247), rgb(245, 245, 247), Color.White, rgb(62, 106, 225), rgb(62, 106, 225)),
        listOf(rgb(62, 106, 225), rgb(29, 29, 31), rgb(208, 16, 26), rgb(52, 199, 89)), lightInk = rgb(29, 29, 31)),
    HUD("OLED Неон", "Чёрный экран, светящиеся контуры и моноширинные цифры",
        Palette(Color.Black, Color.Black, rgb(6, 12, 12), rgb(34, 229, 255), rgb(34, 229, 255)), null,
        listOf(rgb(34, 229, 255), rgb(57, 255, 136), rgb(255, 70, 200))),
    BENTO("Бенто", "Плитки разных размеров, у каждой свой мягкий оттенок",
        Palette(rgb(15, 16, 18), rgb(27, 29, 33), rgb(36, 39, 44), rgb(255, 180, 80), rgb(255, 170, 80)),
        Palette(rgb(240, 240, 243), Color.White, rgb(247, 247, 249), rgb(255, 160, 60), rgb(255, 160, 60)),
        listOf(rgb(255, 170, 70), rgb(124, 106, 255), rgb(48, 200, 160), rgb(255, 92, 122))),
    LCD("Ретро-брелок", "Экран брелока: зелёный ЖК, сегменты и пиктограмма машины",
        Palette(rgb(29, 31, 28), rgb(38, 41, 36), rgb(48, 51, 45), rgb(184, 196, 160), rgb(160, 180, 120)), null,
        emptyList()),
    SPORT("Спорт", "Карбон, рубленые углы, жирный шрифт, высокий контраст",
        Palette(rgb(11, 11, 12), rgb(22, 22, 23), rgb(32, 32, 34), rgb(255, 45, 45), rgb(255, 45, 45)), null,
        listOf(rgb(255, 45, 45), rgb(255, 212, 0)));

    val supportsDark get() = dark != null
    val supportsLight get() = light != null
    val singleMode get() = !(supportsDark && supportsLight)
}

/** Старые пресеты оставлены для совместимости настроек: теперь это акценты «Графита». */
enum class ThemePreset(val title: String, val dark: Palette, val light: Palette) {
    GRAPHITE_AMBER("Графит · янтарь", DesignStyle.GRAPHITE.dark!!, DesignStyle.GRAPHITE.light!!);
    val palette get() = dark
}

/** Тёмная, светлая или как в системе. */
enum class ThemeMode(val title: String) { DARK("Тёмная"), LIGHT("Светлая"), SYSTEM("Как в системе") }

/**
 * Все цвета интерфейса — токены, вычисленные из пресета, акцента и светлой/тёмной темы.
 * Текст на фоне и карточках — с контрастом не ниже 4.5:1 (проверяется тестом).
 */
data class Tokens(
    val light: Boolean,
    val background: Color,
    val card: Color,
    val cardRaised: Color,
    /** Акцент для заливок, значков, переключателей. */
    val accent: Color,
    /** Акцент для текста (в светлой теме — темнее, ради контраста). */
    val accentText: Color,
    val onAccent: Color,
    val glow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** Декор без текста (шевроны, ручки) — достаточно 3:1. */
    val iconMuted: Color,
    val separator: Color,
    val track: Color,
    val fieldBackground: Color,
    val fieldBorder: Color,
    val cardBorderStart: Color,
    val cardBorderEnd: Color,
    val glassAlpha: Float,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val info: Color,
    val hazard: Color,
)

/** Контраст по WCAG. */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance(); val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** Подобрать оттенок цвета с контрастом ≥ ratio к фону (темнее на светлом, светлее на тёмном). */
fun ensureContrast(c: Color, bg: Color, ratio: Float = 4.5f): Color {
    if (contrast(c, bg) >= ratio) return c
    val target = if (bg.luminance() > 0.4f) Color.Black else Color.White
    var t = 0f
    var out = c
    while (t < 1f && contrast(out, bg) < ratio) { t += 0.04f; out = lerp(c, target, t) }
    return out
}

/** Текст поверх заливки: тёмный или белый — какой контрастнее. */
fun Color.onColor(): Color {
    val dark = Color(0xFF111214)
    return if (contrast(dark, this) >= contrast(Color.White, this)) dark else Color.White
}

fun buildTokens(design: DesignStyle, customAccent: Color?, light: Boolean): Tokens {
    val useLight = (light && design.supportsLight) || !design.supportsDark
    val p = (if (useLight) design.light else design.dark)!!
    val accent = customAccent ?: p.accent
    val glow = customAccent ?: p.glow
    return if (useLight) {
        val ink = design.lightInk
        // фон светлее карточек не бывает: проверяем по более тёмной поверхности
        val worst = p.background
        Tokens(
            light = true, background = p.background, card = p.card, cardRaised = p.cardRaised,
            accent = accent, accentText = ensureContrast(accent, worst), onAccent = accent.onColor(), glow = glow,
            textPrimary = ink,
            textSecondary = ensureContrast(ink.copy(alpha = 0.72f).compositeOver(worst), worst),
            textTertiary = ensureContrast(ink.copy(alpha = 0.6f).compositeOver(worst), worst),
            iconMuted = ink.copy(alpha = 0.38f),
            separator = ink.copy(alpha = 0.09f), track = ink.copy(alpha = 0.08f),
            fieldBackground = p.background, fieldBorder = ink.copy(alpha = 0.10f),
            cardBorderStart = ink.copy(alpha = 0.07f), cardBorderEnd = ink.copy(alpha = 0.05f), glassAlpha = 0.85f,
            warning = ensureContrast(Color(0xFFB07A10), worst), danger = ensureContrast(Color(0xFFD12C20), worst),
            onDanger = Color.White, info = ensureContrast(Color(0xFF2468DC), worst), hazard = Color(0xFFFF9800),
        )
    } else {
        val worst = p.cardRaised
        val danger = ensureContrast(Color(0xFFFF5C54), worst)
        Tokens(
            light = false, background = p.background, card = p.card, cardRaised = p.cardRaised,
            accent = accent, accentText = ensureContrast(accent, worst), onAccent = accent.onColor(), glow = glow,
            textPrimary = design.darkInk,
            textSecondary = ensureContrast(design.darkInk.copy(alpha = 0.6f).compositeOver(worst), worst),
            textTertiary = ensureContrast(design.darkInk.copy(alpha = 0.48f).compositeOver(worst), worst),
            iconMuted = Color.White.copy(alpha = 0.32f),
            separator = Color.White.copy(alpha = 0.08f), track = Color.White.copy(alpha = 0.10f),
            fieldBackground = p.cardRaised.copy(alpha = 0.9f), fieldBorder = Color.White.copy(alpha = 0.08f),
            cardBorderStart = Color.White.copy(alpha = 0.15f), cardBorderEnd = Color.White.copy(alpha = 0.03f), glassAlpha = 0.58f,
            warning = ensureContrast(Color(0xFFE6C78C), worst), danger = danger, onDanger = danger.onColor(),
            info = ensureContrast(Color(0xFF66A8FF), worst), hazard = Color(0xFFFFA726),
        )
    }
}

/** Текущая тема. Compose-состояние: экраны перерисовываются при смене цветов. */
object ThemeStore {
    private var prefs: SharedPreferences? = null

    var design by mutableStateOf(DesignStyle.GRAPHITE); private set
    /** Совместимость: «пресет» = дизайн «Графит». */
    val preset get() = ThemePreset.GRAPHITE_AMBER
    /** Свой цвет акцента поверх темы (null — цвет темы). */
    var customAccent by mutableStateOf<Color?>(null); private set
    /** Стеклянные (полупрозрачные) или сплошные карточки. */
    var glassCards by mutableStateOf(true); private set
    var mode by mutableStateOf(ThemeMode.SYSTEM); private set
    /** Тема виджета на рабочем столе (по умолчанию — всегда тёмный графит). */
    var widgetTheme by mutableStateOf(com.vladislav.carcontrol.widget.WidgetTheme.SYSTEM); private set
    /** Системная тема (обновляет AppTheme, а виджет читает из Configuration). */
    var systemDark by mutableStateOf(true)

    val isLight get() = when {
        !design.supportsLight -> false
        !design.supportsDark -> true
        else -> when (mode) { ThemeMode.DARK -> false; ThemeMode.LIGHT -> true; ThemeMode.SYSTEM -> !systemDark }
    }

    /** Что выбрал пользователь (без учёта ограничений дизайна): светлая ли. */
    val modeWantsLight get() = when (mode) { ThemeMode.DARK -> false; ThemeMode.LIGHT -> true; ThemeMode.SYSTEM -> !systemDark }

    /** Токены другого дизайна (живые превью): его же светлая/тёмная, если поддерживает. */
    fun tokensForDesign(d: DesignStyle, light: Boolean = modeWantsLight): Tokens =
        buildTokens(d, if (d == design) customAccent else null, light)

    /** Акцент: свой или первый из вариантов дизайна. */
    val accentChoice: Color? get() = customAccent

    private var cacheKey: Triple<DesignStyle, Color?, Boolean>? = null
    private var cache: Tokens? = null

    val tokens: Tokens get() = tokensFor(isLight)

    fun tokensFor(light: Boolean): Tokens {
        val key = Triple(design, customAccent, light)
        if (key == cacheKey) cache?.let { return it }
        return buildTokens(design, customAccent, light).also { cache = it; cacheKey = key }
    }

    /** Для виджета (вне Compose): светлая ли тема с учётом системной. */
    fun isLight(ctx: Context): Boolean = when {
        !design.supportsLight -> false
        !design.supportsDark -> true
        else -> when (mode) {
            ThemeMode.DARK -> false
            ThemeMode.LIGHT -> true
            ThemeMode.SYSTEM -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
        }
    }

    val palette: Palette get() = tokens.let { Palette(it.background, it.card, it.cardRaised, it.accent, it.glow) }

    fun init(p: SharedPreferences) {
        prefs = p
        design = DesignStyle.entries.firstOrNull { it.name == p.getString("theme.design", null) } ?: DesignStyle.GRAPHITE
        glassCards = p.getBoolean("theme.glass", true)
        customAccent = if (p.contains("theme.accent")) Color(p.getInt("theme.accent", 0)) else null
        // по умолчанию — как в системе
        mode = ThemeMode.entries.firstOrNull { it.name == p.getString("theme.mode", null) } ?: ThemeMode.SYSTEM
        widgetTheme = com.vladislav.carcontrol.widget.WidgetTheme.entries.firstOrNull { it.name == p.getString("widget.theme", null) }
            ?: com.vladislav.carcontrol.widget.WidgetTheme.SYSTEM
    }

    fun choosePreset(@Suppress("UNUSED_PARAMETER") v: ThemePreset) { chooseDesign(DesignStyle.GRAPHITE) }
    fun chooseDesign(d: DesignStyle) { design = d; customAccent = null; save() }
    fun chooseAccent(c: Color?) { customAccent = c; save() }
    fun chooseGlass(v: Boolean) { glassCards = v; save() }
    fun chooseMode(m: ThemeMode) { mode = m; save() }
    fun chooseWidgetTheme(t: com.vladislav.carcontrol.widget.WidgetTheme) { widgetTheme = t; prefs?.edit()?.putString("widget.theme", t.name)?.apply() }

    fun systemLight(ctx: Context) =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES

    /** Светлый ли виджет сейчас. */
    fun widgetLight(ctx: Context): Boolean = when (widgetTheme) {
        com.vladislav.carcontrol.widget.WidgetTheme.DARK -> false
        com.vladislav.carcontrol.widget.WidgetTheme.LIGHT -> true
        com.vladislav.carcontrol.widget.WidgetTheme.SYSTEM -> systemLight(ctx)
    }

    private fun save() {
        prefs?.edit()?.apply {
            putString("theme.design", design.name)
            putBoolean("theme.glass", glassCards)
            putString("theme.mode", mode.name)
            customAccent?.let { putInt("theme.accent", it.toArgb()) } ?: remove("theme.accent")
        }?.apply()
    }
}

/** Подмена токенов для поддерева (живые превью дизайнов). null — текущая тема приложения. */
val LocalTokens = compositionLocalOf<Tokens?> { null }
val LocalDesignStyle = compositionLocalOf<DesignStyle?> { null }

/** Единая палитра и размеры приложения (читает токены текущей темы). */
object Theme {
    private val t: Tokens @Composable @ReadOnlyComposable get() = LocalTokens.current ?: ThemeStore.tokens
    val tokens: Tokens @Composable @ReadOnlyComposable get() = t
    val isLight: Boolean @Composable @ReadOnlyComposable get() = t.light
    val design: DesignStyle @Composable @ReadOnlyComposable get() = LocalDesignStyle.current ?: ThemeStore.design
    val background: Color @Composable @ReadOnlyComposable get() = t.background
    val card: Color @Composable @ReadOnlyComposable get() = t.card
    val cardRaised: Color @Composable @ReadOnlyComposable get() = t.cardRaised
    val accent: Color @Composable @ReadOnlyComposable get() = t.accent
    val accentText: Color @Composable @ReadOnlyComposable get() = t.accentText
    val onAccent: Color @Composable @ReadOnlyComposable get() = t.onAccent
    val glow: Color @Composable @ReadOnlyComposable get() = t.glow

    val separator: Color @Composable @ReadOnlyComposable get() = t.separator
    val track: Color @Composable @ReadOnlyComposable get() = t.track
    val textPrimary: Color @Composable @ReadOnlyComposable get() = t.textPrimary
    val textSecondary: Color @Composable @ReadOnlyComposable get() = t.textSecondary
    val textTertiary: Color @Composable @ReadOnlyComposable get() = t.textTertiary
    val iconMuted: Color @Composable @ReadOnlyComposable get() = t.iconMuted
    val fieldBackground: Color @Composable @ReadOnlyComposable get() = t.fieldBackground
    val fieldBorder: Color @Composable @ReadOnlyComposable get() = t.fieldBorder

    val warning: Color @Composable @ReadOnlyComposable get() = t.warning
    val danger: Color @Composable @ReadOnlyComposable get() = t.danger
    val onDanger: Color @Composable @ReadOnlyComposable get() = t.onDanger
    val info: Color @Composable @ReadOnlyComposable get() = t.info
    val hazard: Color @Composable @ReadOnlyComposable get() = t.hazard

    val cornerRadius = 22.dp
    val smallRadius = 16.dp
    val padding = 20.dp
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val sysDark = isSystemInDarkTheme()
    SideEffect { if (ThemeStore.systemDark != sysDark) ThemeStore.systemDark = sysDark }
    val t = ThemeStore.tokens
    val scheme = if (t.light) lightColorScheme(
        primary = t.accent, onPrimary = t.onAccent, secondary = t.accent,
        background = t.background, surface = t.card, surfaceVariant = t.cardRaised,
        onBackground = t.textPrimary, onSurface = t.textPrimary, onSurfaceVariant = t.textSecondary,
        error = t.danger, outline = t.textTertiary,
    ) else darkColorScheme(
        primary = t.accent, onPrimary = t.onAccent, secondary = t.accent,
        background = t.background, surface = t.card, surfaceVariant = t.cardRaised,
        onBackground = t.textPrimary, onSurface = t.textPrimary, onSurfaceVariant = t.textSecondary,
        error = t.danger, outline = t.textTertiary,
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
