package com.vladislav.carcontrol.logic

import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.StarlineApi
import com.vladislav.carcontrol.notify.EventClassifier
import com.vladislav.carcontrol.notify.NotifKind
import com.vladislav.carcontrol.notify.StarlineText
import com.vladislav.carcontrol.ui.home.CarRenders
import com.vladislav.carcontrol.ui.home.CarRenders.Frame
import com.vladislav.carcontrol.ui.home.openText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenPartsTest {
    @Test fun frameMatrix() {
        // (двери, багажник, капот) → кадр; капот главнее всего
        val expect = mapOf(
            Triple(false, false, false) to Frame.CLOSED,
            Triple(true, false, false) to Frame.DOORS,
            Triple(false, true, false) to Frame.TRUNK,
            Triple(true, true, false) to Frame.OPEN,
            Triple(false, false, true) to Frame.HOOD,
            Triple(true, false, true) to Frame.HOOD,
            Triple(false, true, true) to Frame.HOOD,
            Triple(true, true, true) to Frame.HOOD,
        )
        for ((k, v) in expect) assertEquals(k.toString(), v, CarRenders.frame(k.first, k.second, k.third))
    }

    @Test fun fallbacksWhenPngMissing() {
        // есть только старые 4 файла
        val old = CarRenders.Ids(front = 1, open = 2, frontHazard = 11, openHazard = 12)
        assertEquals(1, old.base(Frame.CLOSED)); assertEquals(2, old.base(Frame.OPEN))
        assertEquals("только двери → «открыто»", 2, old.base(Frame.DOORS))
        assertEquals("только багажник → «открыто»", 2, old.base(Frame.TRUNK))
        assertEquals("капот без файла → закрытый", 1, old.base(Frame.HOOD))
        assertEquals(11, old.hazardFor(1)); assertEquals(12, old.hazardFor(2))
        // все файлы на месте
        val all = old.copy(doors = 3, doorsHazard = 13, trunk = 4, trunkHazard = 14, hood = 5, hoodHazard = 15)
        assertEquals(3, all.base(Frame.DOORS)); assertEquals(4, all.base(Frame.TRUNK)); assertEquals(5, all.base(Frame.HOOD))
        assertEquals(13, all.hazardFor(3)); assertEquals(14, all.hazardFor(4)); assertEquals(15, all.hazardFor(5))
        // кадр есть, а его *_hazard нет → 0 (янтарное свечение), не чужой кадр
        assertEquals(0, old.copy(trunk = 4).hazardFor(4))
    }

    @Test fun badgeText() {
        assertEquals("Открыта дверь", openText(true, false, false))
        assertEquals("Открыт багажник", openText(false, true, false))
        assertEquals("Открыт капот", openText(false, false, true))
        assertEquals("Открыты дверь и багажник", openText(true, true, false))
        assertEquals("Открыты дверь и капот", openText(true, false, true))
        assertEquals("Открыты багажник и капот", openText(false, true, true))
        assertEquals("Открыты дверь, багажник и капот", openText(true, true, true))
        assertEquals("", openText(false, false, false))
    }

    @Test fun parserKeepsTrunkSeparate() {
        val s = StarlineApi.parseDevice(JSONObject("""{"device_id":"1","state":{"door":false,"trunk":true,"hood":false}}"""))
        assertFalse(s.doorsOpen); assertTrue(s.trunkOpen); assertFalse(s.hoodOpen)
        val h = StarlineApi.parseDevice(JSONObject("""{"device_id":"1","state":{"door":1,"trunk":0,"hood":1}}"""))
        assertTrue(h.doorsOpen); assertFalse(h.trunkOpen); assertTrue(h.hoodOpen)
    }

    @Test fun notificationsSeparateKinds() {
        assertEquals(NotifKind.TRUNK, StarlineText.parse(null, "Сигнализация StarLine: Багажник открыт").kind)
        assertEquals(NotifKind.DOORS, StarlineText.parse(null, "Сигнализация StarLine: Открыта дверь").kind)
        assertEquals(NotifKind.HOOD, StarlineText.parse(null, "Сигнализация StarLine: Капот открыт").kind)
        val b = CarStore.demoState()
        assertEquals(listOf(NotifKind.TRUNK), EventClassifier.classify(b, b.copy(trunkOpen = true)))
        assertEquals(listOf(NotifKind.DOORS), EventClassifier.classify(b, b.copy(doorsOpen = true)))
    }

    @Test fun snapshotKeepsParts() {
        val w = com.vladislav.carcontrol.data.WidgetSnapshot.from(CarStore.demoState().copy(trunkOpen = true, hoodOpen = true))
        assertFalse(w.doorsOpen); assertTrue(w.trunkOpen); assertTrue(w.hoodOpen); assertTrue(w.doorsOrTrunkOpen)
        assertEquals(w, com.vladislav.carcontrol.data.WidgetSnapshot.fromJson(JSONObject(w.toJson().toString())))
    }
}
