package com.vladislav.carcontrol.core

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladislav.carcontrol.R

/**
 * Звуки и вибрация. Звуки свои (синтезированы под пьезосирену), короткие — через SoundPool.
 * Молчат, если телефон в беззвучном/вибро-режиме, и не забирают аудиофокус у музыки.
 */
object Feedback {
    enum class Sound(val res: Int) {
        CHIRP1(R.raw.chirp1), CHIRP2(R.raw.chirp2), FIND(R.raw.find), SUCCESS(R.raw.success),
        ERROR(R.raw.error), TAP(R.raw.tap), ENGINE(R.raw.engine), ALARM(R.raw.alarm)
    }

    private var pool: SoundPool? = null
    private val ids = HashMap<Sound, Int>()
    private var alarmPlayer: android.media.MediaPlayer? = null
    private var appCtx: Context? = null
    private var prefs: SharedPreferences? = null
    private var audio: AudioManager? = null
    private var vibrator: Vibrator? = null

    var soundsOn by mutableStateOf(true); private set
    var hapticsOn by mutableStateOf(true); private set

    fun init(ctx: Context, prefs: SharedPreferences) {
        if (pool != null) return
        this.prefs = prefs
        appCtx = ctx.applicationContext
        soundsOn = prefs.getBoolean("fx.sounds", true)
        hapticsOn = prefs.getBoolean("fx.haptics", true)
        audio = ctx.getSystemService(AudioManager::class.java)
        vibrator = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build().also { p -> Sound.entries.forEach { ids[it] = p.load(ctx, it.res, 1) } }
    }

    fun setSounds(on: Boolean) { soundsOn = on; prefs?.edit()?.putBoolean("fx.sounds", on)?.apply(); if (!on) stopAlarm() }
    fun setHaptics(on: Boolean) { hapticsOn = on; prefs?.edit()?.putBoolean("fx.haptics", on)?.apply() }

    private val silent get() = audio?.ringerMode?.let { it != AudioManager.RINGER_MODE_NORMAL } ?: false

    fun play(s: Sound, loop: Boolean = false): Int {
        if (!soundsOn || silent) return 0
        val p = pool ?: return 0
        val id = ids[s] ?: return 0
        val vol = if (s == Sound.TAP) 0.3f else 0.8f
        return p.play(id, vol, vol, 1, if (loop) -1 else 0, 1f)
    }

    /**
     * Сирена по кругу, пока идёт тревога. alarm.wav — 20-секундная бесшовная петля (≈1,7 МБ PCM):
     * это больше буфера SoundPool, поэтому играет MediaPlayer с isLooping.
     */
    fun startAlarm() {
        vibrate(longArrayOf(0, 120, 80, 120))
        if (alarmPlayer != null || !soundsOn || silent) return
        val ctx = appCtx ?: return
        alarmPlayer = runCatching {
            android.media.MediaPlayer.create(ctx, R.raw.alarm, AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                0)?.apply { isLooping = true; setVolume(0.8f, 0.8f); start() }
        }.getOrNull()
    }

    fun stopAlarm() {
        previewing = false
        mainHandler.removeCallbacks(stopPreviewRunnable)
        alarmPlayer?.let { runCatching { it.stop() }; it.release() }
        alarmPlayer = null
    }

    /** Прослушивание сирены из настроек: 4 с, повторное нажатие — стоп. Таймер не зависит от экрана. */
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val stopPreviewRunnable = Runnable { stopPreview() }
    private var previewing = false

    fun previewAlarm() {
        if (previewing) { stopPreview(); return }
        if (alarmPlayer != null) return            // идёт настоящая тревога — не трогаем
        startAlarm()
        if (alarmPlayer == null) return            // звук выключен или беззвучный режим
        previewing = true
        mainHandler.postDelayed(stopPreviewRunnable, 4000)
    }

    /** Остановить только прослушивание (настоящую тревогу не глушит). */
    fun stopPreview() {
        mainHandler.removeCallbacks(stopPreviewRunnable)
        if (previewing) { previewing = false; stopAlarm() }
    }

    fun tap() { play(Sound.TAP); haptic(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_TICK else -1, 8) }
    fun impact() = haptic(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_CLICK else -1, 15)
    fun success() { play(Sound.SUCCESS); haptic(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_CLICK else -1, 20) }
    fun error() { play(Sound.ERROR); vibrate(longArrayOf(0, 40, 60, 40)) }

    private fun haptic(predefined: Int, fallbackMs: Long) {
        val v = vibrator ?: return
        if (!hapticsOn || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 29 && predefined >= 0) v.vibrate(VibrationEffect.createPredefined(predefined))
            else v.vibrate(VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun vibrate(pattern: LongArray) {
        val v = vibrator ?: return
        if (!hapticsOn || !v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }
}
