package com.vladislav.carcontrol.logic

import com.vladislav.carcontrol.data.AlarmCause
import com.vladislav.carcontrol.data.AlarmHints
import com.vladislav.carcontrol.data.StarlineApi
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmCauseTest {
    @Test fun fromDeviceAlarmState() {
        val d = JSONObject("""{"device_id":"1","state":{"alarm":1,"door":0},
            "alarm_state":{"shock_h":false,"shock_l":true,"tilt":false,"door":false,"hood":false,"trunk":false,"ts":1700000000}}""")
        val s = StarlineApi.parseDevice(d)
        assertEquals(AlarmCause.SHOCK, s.alarmCause)
        assertEquals("тревога не открывает двери", false, s.doorsOrTrunkOpen)
        assertEquals(AlarmCause.DOOR, AlarmCause.fromDevice(JSONObject("""{"alarm_state":{"door":1}}""")))
        assertEquals(AlarmCause.TILT, AlarmCause.fromDevice(JSONObject("""{"alarm_state":{"tilt":"1"}}""")))
        assertNull("незнакомый формат — просто «Тревога!»", AlarmCause.fromDevice(JSONObject("""{"alarm_state":{"xyz":1}}""")))
        assertNull(AlarmCause.fromDevice(JSONObject("""{"alarm_state":"weird"}""")))
        assertNull("без тревоги причины нет", StarlineApi.parseDevice(JSONObject("""{"device_id":"1","state":{"alarm":0},"alarm_state":{"shock_l":1}}""")).alarmCause)
    }

    @Test fun fromNotificationText() {
        assertEquals(AlarmCause.SHOCK, AlarmCause.fromText("Сигнализация StarLine: Тревога! Сработал датчик удара"))
        assertEquals(AlarmCause.TILT, AlarmCause.fromText("Датчик наклона"))
        assertEquals(AlarmCause.MOVE, AlarmCause.fromText("Тревога: датчик движения"))
        assertEquals(AlarmCause.TRUNK, AlarmCause.fromText("Открыт багажник"))
        assertNull(AlarmCause.fromText("Двигатель запущен"))
    }

    @Test fun hintExpiresAfterTwoMinutes() {
        AlarmHints.put(AlarmCause.SHOCK, 1_000)
        assertEquals(AlarmCause.SHOCK, AlarmHints.recent(1_000 + 119_000))
        assertNull(AlarmHints.recent(1_000 + 121_000))
        AlarmHints.clear()
    }
}
