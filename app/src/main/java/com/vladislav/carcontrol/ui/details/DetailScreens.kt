package com.vladislav.carcontrol.ui.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.ScrollScreen
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.home.EventRow
import com.vladislav.carcontrol.ui.theme.Theme

/** Полный журнал за 2 дня (по дням). Загружен главным экраном; ⟳ — перезапросить. */
@Composable
fun EventsScreen(store: CarStore, onBack: () -> Unit) {
    ScrollScreen("События", onBack, trailing = {
        Icon(Icons.Rounded.Refresh, "Обновить", tint = Theme.accentText, modifier = Modifier.size(24.dp).pressable { store.loadEvents() })
    }) {
        if (store.eventsLoading && store.events.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Theme.accent)
            }
        }
        store.events.groupBy { Fmt.dayKey(it.date) }.toSortedMap(compareByDescending { it }).forEach { (day, items) ->
            Group(Fmt.dayTitle(day)) {
                items.sortedByDescending { it.date }.forEachIndexed { i, e ->
                    if (i > 0) RowDivider(64.dp)
                    EventRow(e)
                }
            }
        }
        if (!store.eventsLoading && store.events.isEmpty()) {
            Text("Событий за 2 дня нет", color = Theme.textSecondary, fontSize = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
        }
    }
}
