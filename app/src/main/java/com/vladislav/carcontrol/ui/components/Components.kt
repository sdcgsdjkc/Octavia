package com.vladislav.carcontrol.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ThemeStore
import com.vladislav.carcontrol.ui.theme.onColor
import com.vladislav.carcontrol.ui.theme.ensureContrast

/** Тонкие крупные цифры с моноширинными числами (не прыгают при обновлении). */
val NumberStyle = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum")

/** Фон карточки: сплошной или «стекло» (полупрозрачный тон темы + тонкая светлая кромка). */
@Composable
fun Modifier.cardBackground(radius: Dp = Theme.cornerRadius, raised: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val base = if (raised) Theme.cardRaised else Theme.card
    val t = Theme.tokens
    val border = Brush.linearGradient(listOf(t.cardBorderStart, t.cardBorderEnd), start = Offset.Zero, end = Offset.Infinite)
    return if (ThemeStore.glassCards) {
        // тёмная: полупрозрачный тон темы; светлая: белое ~85% с тонкой кромкой
        val a = t.glassAlpha
        this.clip(shape)
            .background(Brush.verticalGradient(listOf(base.copy(alpha = minOf(1f, a + 0.08f)), base.copy(alpha = a))))
            .border(0.8.dp, border, shape)
    } else {
        this.clip(shape).background(base).then(if (t.light) Modifier.border(0.8.dp, border, shape) else Modifier)
    }
}

/** Нажатие: короткая пружина + звук/вибрация, без ripple. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(enabled: Boolean = true, onLongClick: (() -> Unit)? = null, role: Role? = Role.Button,
                       onClickLabel: String? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    return this.scale(scale).combinedClickable(source, null, enabled = enabled, role = role, onClickLabel = onClickLabel,
        onLongClick = onLongClick?.let { l -> { Feedback.impact(); l() } }) { Feedback.tap(); onClick() }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, padding: Dp = Theme.padding, radius: Dp = Theme.cornerRadius,
            onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .cardBackground(radius)
            .padding(padding),
        content = content,
    )
}

/** Фон экрана + мягкое свечение цвета темы (под стеклянными карточками оно просвечивает). */
@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glow = Theme.glow
    val glowAlpha = if (Theme.isLight) 0.10f else 0.16f
    Box(modifier.fillMaxSize().background(Theme.background).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow.copy(alpha = glowAlpha), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.3f), radius = size.maxDimension * 0.55f))
    }) {
        content()
    }
}

/** Подпись + крупное значение (Салон 26 °C). */
@Composable
fun StatValue(title: String, value: String, modifier: Modifier = Modifier, alignment: Alignment.Horizontal = Alignment.Start,
              valueColor: Color = Theme.textPrimary) {
    Column(modifier, horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 14.sp, color = Theme.textSecondary)
        Text(value, style = NumberStyle, fontSize = 30.sp, color = valueColor, maxLines = 1)
    }
}

/** Строка списка: иконка, заголовок, подзаголовок, шеврон. */
@Composable
fun NavRow(icon: ImageVector, title: String, subtitle: String? = null, tint: Color = Theme.textSecondary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary)
            if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = Theme.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Theme.textTertiary)
    }
}

/** Плитка-ссылка (События, Поездки). */
@Composable
fun LinkTile(icon: ImageVector, title: String, modifier: Modifier = Modifier, tint: Color = Theme.accent, onClick: () -> Unit) {
    Row(modifier.pressable(onClick = onClick).cardBackground(Theme.smallRadius + 4.dp).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, maxLines = 1,
            modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = Theme.textTertiary, modifier = Modifier.size(20.dp))
    }
}

/** Круглая кнопка действия под машиной. [caution] — опасная команда (режим СТО): значок предупреждающим цветом. */
@Composable
fun ActionButton(icon: ImageVector, title: String, active: Boolean, modifier: Modifier = Modifier,
                 activeColor: Color = Theme.accent, busy: Boolean = false, disabled: Boolean = false, caution: Boolean = false,
                 onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val tint by animateColorAsState(when {
        disabled -> Theme.textTertiary
        active -> activeColor
        caution -> ensureContrast(Theme.warning, Theme.background)
        else -> Theme.textPrimary
    }, label = "tint")
    val textColor = if (active && !disabled) ensureContrast(activeColor, Theme.background) else if (disabled) tint else Theme.textPrimary
    Column(modifier.pressable(enabled = !disabled && !busy, onLongClick = onLongClick, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(62.dp)
                .then(if (active && !disabled) Modifier.clip(CircleShape).background(activeColor.copy(alpha = 0.16f))
                    .border(1.dp, activeColor.copy(alpha = 0.55f), CircleShape)
                else if (caution && !disabled) Modifier.clip(CircleShape).background(Theme.warning.copy(alpha = 0.12f))
                    .border(1.dp, Theme.warning.copy(alpha = 0.6f), CircleShape)
                else Modifier.cardBackground(31.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), color = Theme.textPrimary, strokeWidth = 2.dp)
            else Icon(icon, null, tint = if (active && !disabled) textColor else tint, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(7.dp))
        FitText(title, 14.sp, color = textColor, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 17.sp)
    }
}

/**
 * Текст, который не рвёт слова и не обрезается: при нехватке места шрифт плавно уменьшается (не меньше [minScale]).
 * Нужен для подписей кнопок при крупном шрифте системы.
 */
@Composable
fun FitText(text: String, fontSize: TextUnit, modifier: Modifier = Modifier, color: Color = Theme.textPrimary, maxLines: Int = 1,
            fontWeight: FontWeight? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
            letterSpacing: TextUnit = TextUnit.Unspecified, fontFamily: FontFamily? = null, style: TextStyle = TextStyle.Default,
            minScale: Float = 0.55f) {
    var scale by remember(text, fontSize, maxLines) { mutableFloatStateOf(1f) }
    var ready by remember(text, fontSize, maxLines) { mutableStateOf(false) }
    Text(text, modifier.drawWithContent { if (ready) drawContent() }, color = color, fontSize = fontSize * scale, fontWeight = fontWeight,
        fontFamily = fontFamily, letterSpacing = if (letterSpacing == TextUnit.Unspecified) letterSpacing else letterSpacing * scale,
        textAlign = textAlign, lineHeight = if (lineHeight == TextUnit.Unspecified) lineHeight else lineHeight * scale,
        maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Clip, style = style,
        onTextLayout = { r -> if ((r.hasVisualOverflow || brokeWord(r, text)) && scale > minScale) scale *= 0.92f else ready = true })
}

/** Перенос посреди слова: строка закончилась на букве и следующая началась с буквы. */
internal fun brokeWord(r: TextLayoutResult, text: String): Boolean {
    for (i in 0 until r.lineCount - 1) {
        val end = r.getLineEnd(i)
        if (end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()) return true
    }
    return false
}

/** Заголовок экрана: «назад», название, справа — действие. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable { Feedback.tap(); onBack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Назад", tint = Theme.accentText, modifier = Modifier.size(20.dp))
            }
        } else Spacer(Modifier.width(44.dp))
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f), maxLines = 1)
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) { trailing?.invoke() }
    }
}

/** Экран с заголовком и прокруткой. */
@Composable
fun ScrollScreen(title: String, onBack: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null,
                 content: @Composable ColumnScope.() -> Unit) {
    AppBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title, onBack, trailing)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

/** Группа строк как в iOS Form: подпись сверху, карточка, пояснение снизу. */
@Composable
fun Group(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (header != null) Text(header.uppercase(), fontSize = 13.sp, color = Theme.textSecondary, letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().cardBackground(Theme.smallRadius + 2.dp), content = content)
        if (footer != null) Text(footer, fontSize = 14.sp, color = Theme.textTertiary, lineHeight = 19.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
    }
}

@Composable
fun RowDivider(start: Dp = 16.dp) = Box(Modifier.padding(start = start).fillMaxWidth().height(0.6.dp).background(Theme.separator))

/** Строка «заголовок — значение». */
@Composable
fun ValueRow(title: String, value: String, valueColor: Color = Theme.textSecondary, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { Feedback.tap(); onClick() } else Modifier)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = Theme.accentText, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)) }
        Text(title, fontSize = 16.sp, color = Theme.textPrimary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 16.sp, color = valueColor, textAlign = TextAlign.End)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, icon: ImageVector? = null, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    // одна точка фокуса для TalkBack: вся строка — переключатель
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { Feedback.tap(); onChange(it) }
        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = if (checked) Theme.accent else Theme.textTertiary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Theme.textPrimary)
            if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = Theme.textTertiary, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(8.dp))
        AppSwitch(checked, null)
    }
}

@Composable
fun AppSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    Switch(checked, onChange, colors = SwitchDefaults.colors(
        checkedThumbColor = Theme.onAccent, checkedTrackColor = Theme.accent, checkedBorderColor = Theme.accent,
        uncheckedThumbColor = Theme.textSecondary, uncheckedTrackColor = Theme.track, uncheckedBorderColor = Theme.textTertiary,
    ))
}

/** Кнопка-акцент на всю ширину. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false,
                  color: Color = Theme.accent, acceptInput: Boolean = true, onClick: () -> Unit) {
    val bg = if (enabled) color else color.copy(alpha = 0.3f)
    // acceptInput = false: выглядит как обычно, но нажатия пока не принимает (защита от двойного нажатия)
    Box(modifier.fillMaxWidth().heightIn(min = 54.dp).pressable(enabled = enabled && !busy && acceptInput, onClick = onClick)
        .clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = color.onColor(), strokeWidth = 2.dp)
        else Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            color = if (enabled) color.onColor() else color.onColor().copy(alpha = 0.6f))
    }
}

/** Вторичная кнопка (прозрачная, текст акцентом или своим цветом). */
@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, color: Color = Theme.textPrimary, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().heightIn(min = 52.dp).pressable(onClick = onClick).cardBackground(16.dp, raised = true)
        .padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = color, textAlign = TextAlign.Center)
    }
}

/** Поле ввода в стиле приложения. */
@Composable
fun AppTextField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
                 placeholder: String = "", secret: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
                 monospace: Boolean = false, center: Boolean = false) {
    var reveal by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        if (label.isNotEmpty()) Text(label, fontSize = 14.sp, color = Theme.textSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Theme.fieldBackground)
            .border(0.8.dp, Theme.fieldBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val style = TextStyle(fontSize = 17.sp, color = Theme.textPrimary, textAlign = if (center) TextAlign.Center else TextAlign.Start,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default)
            Box(Modifier.weight(1f).padding(vertical = 15.dp)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style.copy(color = Theme.textTertiary), modifier = Modifier.fillMaxWidth())
                BasicTextField(value, onChange, singleLine = true, textStyle = style, cursorBrush = SolidColor(Theme.accent),
                    visualTransformation = if (secret && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, autoCorrect = false),
                    modifier = Modifier.fillMaxWidth())
            }
            if (secret) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { reveal = !reveal }
                    .semantics { contentDescription = if (reveal) "Скрыть пароль" else "Показать пароль" }, contentAlignment = Alignment.Center) {
                    Icon(if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null,
                        tint = Theme.textTertiary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

/**
 * Затемнение + карточка (подтверждение команды и т.п.), рисуется в дереве экрана.
 * Появляется с короткой анимацией; [alignTop] — карточка сверху (чтобы не оказаться под пальцем).
 */
@Composable
fun BottomSheetOverlay(visible: Boolean, onDismiss: () -> Unit, alignTop: Boolean = false, hidden: Boolean = false,
                       content: @Composable ColumnScope.() -> Unit) {
    if (!visible) return
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val appear = remember { Animatable(0f) }
    // пока окно невидимо (выбирается, сверху оно или снизу) — без сдвига и анимации
    LaunchedEffect(hidden) { if (!hidden) appear.animateTo(1f, tween(220)) }
    val shift = with(LocalDensity.current) { 48.dp.toPx() }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (hidden) 0f else 1f }
        .background(Color.Black.copy(alpha = 0.55f * appear.value))
        .clickable(remember { MutableInteractionSource() }, null) { onDismiss() }) {
        Column(
            Modifier.align(if (alignTop) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth()
                .then(if (alignTop) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()).padding(12.dp)
                .graphicsLayer { if (!hidden) { alpha = appear.value; translationY = (1f - appear.value) * shift * (if (alignTop) -1f else 1f) } }
                .clip(RoundedCornerShape(28.dp)).background(Theme.card).border(0.8.dp, Theme.fieldBorder, RoundedCornerShape(28.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(PaddingValues(20.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
