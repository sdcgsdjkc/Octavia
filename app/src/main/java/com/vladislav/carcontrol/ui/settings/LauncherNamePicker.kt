package com.vladislav.carcontrol.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.data.LauncherAlias
import com.vladislav.carcontrol.data.LauncherName
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.theme.Theme

const val LAUNCHER_NOTE = "Иконка на рабочем столе может пропасть на пару секунд и появиться с новым названием; " +
    "ярлык или виджет, возможно, придётся добавить заново."

private fun choose(ctx: android.content.Context, a: LauncherAlias) {
    if (a == LauncherName.selected) return
    Feedback.tap()
    LauncherName.select(ctx, a)
    if (Services.ready) Services.store.applyName()
}

/** Список названий с отметкой (Настройки → Оформление). */
@Composable
fun LauncherNameGroup() {
    val ctx = LocalContext.current
    Group("Название на рабочем столе", LAUNCHER_NOTE) {
        LauncherAlias.entries.forEachIndexed { i, a ->
            if (i > 0) RowDivider()
            val sel = a == LauncherName.selected
            Row(Modifier.fillMaxWidth().clickable { choose(ctx, a) }.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(a.label, fontSize = 16.sp, color = Theme.textPrimary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f))
                // радиокнопка
                Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (sel) Theme.accent else Theme.iconMuted, CircleShape),
                    contentAlignment = Alignment.Center) {
                    if (sel) Box(Modifier.size(12.dp).clip(CircleShape).background(Theme.accent))
                }
            }
        }
    }
}

/** Компактный выбор «чипами» (онбординг). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherNameChips() {
    val ctx = LocalContext.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LauncherAlias.entries.forEach { a ->
            val sel = a == LauncherName.selected
            Text(a.label, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                color = if (sel) Theme.onAccent else Theme.textPrimary,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) Theme.accent else Theme.track)
                    .clickable { choose(ctx, a) }.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}
