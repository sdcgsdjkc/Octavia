package com.vladislav.carcontrol.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.Biometrics
import com.vladislav.carcontrol.data.AuthKind
import com.vladislav.carcontrol.data.AuthPrefs
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.SwitchRow
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * «Спрашивать отпечаток/пароль телефона перед…» — по каждой команде + «Не спрашивать никогда».
 * Общий для онбординга и Настройки → Безопасность. [available] можно подставить в тестах.
 */
@Composable
fun AuthToggles(available: Boolean? = null, header: String? = "Спрашивать отпечаток или пароль телефона перед…") {
    val ctx = LocalContext.current
    val canAuth = available ?: remember { Biometrics.available(ctx) }
    if (!canAuth) Text("На телефоне не настроен отпечаток или PIN — подтверждение будет только кнопкой.",
        fontSize = 14.sp, color = Theme.warning, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 4.dp))
    val enabled = canAuth && !AuthPrefs.never
    Group(header, "Перед каждой командой приложение всё равно переспросит — отпечаток нужен как вторая защита.") {
        AuthKind.entries.forEachIndexed { i, k ->
            if (i > 0) RowDivider()
            androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f }) {
                SwitchRow(k.title, AuthPrefs.kinds[k] == true) {
                    if (enabled) AuthPrefs.changeKind(k, it)
                }
            }
        }
    }
    Group {
        androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = if (canAuth) 1f else 0.45f }) {
            SwitchRow("Не спрашивать никогда", AuthPrefs.never, Icons.Rounded.Warning) { if (canAuth) AuthPrefs.changeNever(it) }
        }
        if (AuthPrefs.never) Text("Любой, у кого в руках разблокированный телефон, сможет управлять машиной.", fontSize = 14.sp,
            color = Theme.danger, lineHeight = 19.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}
