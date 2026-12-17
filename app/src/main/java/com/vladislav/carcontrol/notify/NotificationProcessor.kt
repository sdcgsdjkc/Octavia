package com.vladislav.carcontrol.notify

import com.vladislav.carcontrol.data.CarState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Уведомления StarLine 2 → наши уведомления.
 *  1. Текст знакомый — сразу показываем своё (без запроса), StarLine-овское скрываем, если своё показали.
 *  2. В любом случае — ОДНО обновление данных (пачка уведомлений за 15 с = один запрос), чтобы обновить экран и виджет.
 *  3. Текст незнакомый — классифицируем по разнице состояний до/после; разницы нет — «Прочее» с исходным текстом.
 * Если разница состояний противоречит тексту — верим тексту (уведомление по тексту уже показано).
 */
class NotificationProcessor(
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val settings: () -> NotifSettingsView,
    private val carName: () -> String,
    private val currentState: () -> CarState,
    /** Один запрос к StarLine + применение к приложению/виджету. null — не обновили (лимит, нет сессии, сеть). */
    private val refresh: suspend () -> CarState?,
    /** Показать наше уведомление; false — не показано (нет разрешения и т.п.). */
    private val post: (kind: NotifKind, title: String, body: String) -> Boolean,
    private val cancelSource: (key: String) -> Unit,
    private val log: (StarlineNotif) -> Unit = {},
    /** Текст про тревогу, приложение открыто — включить сирену и аварийку сразу. */
    private val onAlarmText: () -> Unit = {},
) {
    /** Срез настроек (в тестах — свой). */
    data class NotifSettingsView(val isOn: (NotifKind) -> Boolean, val hideStarline: Boolean)

    private val unknown = mutableListOf<StarlineNotif>()
    private var job: Job? = null
    private var fetching = false
    private var again = false
    private var lastRefreshAt = Long.MIN_VALUE / 2

    /** Сколько раз обновляли данные (для тестов). */
    var refreshes = 0; private set

    fun onPosted(n: StarlineNotif) {
        log(n)
        com.vladislav.carcontrol.data.AlarmCause.fromText(listOfNotNull(n.title, n.text).joinToString(" "))?.let {
            com.vladislav.carcontrol.data.AlarmHints.put(it, clock())
        }
        val p = StarlineText.parse(n.title, n.text)
        if (p.kind != NotifKind.OTHER) {
            postFor(p.kind, p.body, listOf(n))
            if (p.kind == NotifKind.ALARM) onAlarmText()
        } else {
            synchronized(unknown) { unknown += n }
        }
        scheduleRefresh()
    }

    private fun postFor(kind: NotifKind, body: String, sources: List<StarlineNotif>) {
        val s = settings()
        if (!s.isOn(kind)) return
        val ok = post(kind, carName(), body)
        // скрываем оригинал StarLine только если своё действительно показали
        if (ok && s.hideStarline) sources.forEach { cancelSource(it.key) }
    }

    private fun scheduleRefresh() {
        if (job?.isActive == true) { if (fetching) again = true; return }
        job = scope.launch {
            do {
                again = false
                val wait = (lastRefreshAt + COALESCE_MS - clock()).coerceAtLeast(0)
                if (wait > 0) delay(wait)
                fetching = true
                lastRefreshAt = clock()
                val batch = synchronized(unknown) { unknown.toList().also { unknown.clear() } }
                val old = currentState()
                val new = runCatching { refresh() }.getOrNull()
                refreshes++
                fetching = false
                if (batch.isNotEmpty()) {
                    val kinds = if (new != null) EventClassifier.classify(old, new) else emptyList()
                    if (kinds.isEmpty()) batch.forEach { n -> postFor(NotifKind.OTHER, StarlineText.parse(n.title, n.text).body, listOf(n)) }
                    else {
                        val src = batch.lastOrNull()?.let { StarlineText.parse(it.title, it.text).source }
                        kinds.forEach { k -> postFor(k, ParsedText(k, "", src).body, batch) }
                    }
                }
            } while (again)
        }
    }

    companion object { const val COALESCE_MS = 15_000L }
}
