package com.vladislav.carcontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.vladislav.carcontrol.ui.theme.ensureContrast
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.ScrollScreen
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.components.cardBackground
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * Редактор кнопок: «На экране» (перетаскивание за ≡, убрать −), «Можно добавить» (+), «Сбросить».
 * В списках — только то, что умеет сигнализация этой машины.
 */
@Composable
fun ActionsEditorScreen(store: CarStore, onBack: () -> Unit) {
    val s = store.state
    val shown = HomeLayout.visible(s)
    val available = HomeLayout.available(s)
    ScrollScreen("Кнопки", onBack) {
        Group("На экране", "Охрана и Запуск — крупные кнопки, остальные — по 4 в ряд. Порядок меняется перетаскиванием за ≡ (в TalkBack — действия «Выше» и «Ниже»).") {
            if (shown.isEmpty()) Text("Ничего нет — добавьте кнопки ниже", fontSize = 15.sp, color = Theme.textSecondary,
                modifier = Modifier.padding(16.dp))
            val current by rememberUpdatedState(shown)
            var dragging by remember { mutableStateOf<CarAction?>(null) }
            var offset by remember { mutableFloatStateOf(0f) }
            var rowH by remember { mutableIntStateOf(1) }
            shown.forEachIndexed { i, a ->
                key(a) {
                    if (i > 0) RowDivider(56.dp)
                    val dragged = dragging == a
                    val idx = i
                    Row(Modifier.zIndex(if (dragged) 1f else 0f).onSizeChanged { rowH = it.height }
                        // замена перетаскиванию для TalkBack и Switch Access
                        .semantics {
                            customActions = buildList {
                                if (idx > 0) add(CustomAccessibilityAction("Выше") { HomeLayout.swap(a, current[idx - 1]); true })
                                if (idx < current.lastIndex) add(CustomAccessibilityAction("Ниже") { HomeLayout.swap(a, current[idx + 1]); true })
                            }
                        }
                        .graphicsLayer { translationY = if (dragged) offset else 0f }
                        .then(if (dragged) Modifier.cardBackground(14.dp, raised = true) else Modifier)
                        .padding(end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DragHandle, "Перетащить", tint = Theme.iconMuted, modifier = Modifier
                            .pointerInput(a) {
                                detectDragGestures(
                                    onDragStart = { dragging = a; offset = 0f; Feedback.impact() },
                                    onDragEnd = { dragging = null; offset = 0f },
                                    onDragCancel = { dragging = null; offset = 0f },
                                ) { ch, d ->
                                    ch.consume(); offset += d.y
                                    val idx = current.indexOf(a)
                                    if (offset > rowH / 2f && idx < current.lastIndex) {
                                        HomeLayout.swap(a, current[idx + 1]); offset -= rowH; Feedback.tap()
                                    } else if (offset < -rowH / 2f && idx > 0) {
                                        HomeLayout.swap(a, current[idx - 1]); offset += rowH; Feedback.tap()
                                    }
                                }
                            }.padding(14.dp).size(22.dp))
                        ActionRowText(a, Modifier.weight(1f))
                        RoundIconButton(Icons.Rounded.Remove, "Убрать «${a.title}»", Theme.danger) { HomeLayout.remove(a) }
                    }
                }
            }
        }
        Group("Можно добавить", if (available.isEmpty()) "Все доступные кнопки уже на экране." else null) {
            available.forEachIndexed { i, a ->
                if (i > 0) RowDivider(56.dp)
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(4.dp))
                    ActionRowText(a, Modifier.weight(1f))
                    RoundIconButton(Icons.Rounded.Add, "Добавить «${a.title}»", Theme.accent) { HomeLayout.add(a) }
                }
            }
        }
        Text("Показаны только функции, которые поддерживает сигнализация этой машины. Команды всегда просят подтверждения.",
            fontSize = 14.sp, color = Theme.textTertiary, lineHeight = 19.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
        SecondaryButton("Вернуть кнопки по умолчанию", color = Theme.accentText) { HomeLayout.reset() }
    }
}

@Composable
private fun ActionRowText(a: CarAction, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Theme.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(a.icon, null, tint = Theme.accentText, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(a.title + if (a.isBig) " (крупная кнопка)" else "", fontSize = 16.sp, color = Theme.textPrimary, fontWeight = FontWeight.Medium)
            Text(a.subtitle, fontSize = 14.sp, color = if (a == CarAction.VALET) ensureContrast(Theme.warning, Theme.card) else Theme.textTertiary, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = if (color == Theme.danger) Theme.onDanger else Theme.onAccent, modifier = Modifier.size(20.dp))
        }
    }
}
