package com.vladislav.carcontrol.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.toArgb
import com.vladislav.carcontrol.MainActivity
import com.vladislav.carcontrol.R
import com.vladislav.carcontrol.ui.theme.ThemeStore

/** Наши уведомления: каналы со звуками сигнализации и показ. */
object Notifier {
    private fun sound(ctx: Context, res: Int): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${ctx.packageName}/$res")

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        for (c in NotifKind.Channel.entries) {
            val importance = if (c == NotifKind.Channel.ALARM) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            val ch = NotificationChannel(c.id, c.title, importance)
            when (c) {
                NotifKind.Channel.ALARM -> {
                    ch.setSound(sound(ctx, R.raw.alarm), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    ch.enableVibration(true); ch.vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
                    ch.setBypassDnd(false)
                }
                NotifKind.Channel.ARM -> ch.setSound(sound(ctx, R.raw.chirp1), attrs)
                NotifKind.Channel.DISARM -> ch.setSound(sound(ctx, R.raw.chirp2), attrs)
                NotifKind.Channel.ENGINE -> ch.setSound(sound(ctx, R.raw.engine), attrs)
                else -> Unit   // звук по умолчанию
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun canPost(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }

    /** @return true — уведомление показано. */
    fun post(ctx: Context, kind: NotifKind, title: String, body: String): Boolean {
        if (!canPost(ctx)) return false
        ensureChannels(ctx)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, kind.channel.id)
            .setSmallIcon(R.drawable.ic_car)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(ThemeStore.tokensFor(false).accent.toArgb())
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(if (kind == NotifKind.ALARM) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
            .setPriority(if (kind == NotifKind.ALARM) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(ctx).notify(1000 + kind.ordinal, n); true
        }.getOrDefault(false)
    }

    /** Есть ли у приложения доступ к уведомлениям (NotificationListenerService). */
    fun listenerEnabled(ctx: Context) = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun installedStarline(ctx: Context): String? = StarlineNotificationListener.PACKAGES.firstOrNull { p ->
        runCatching { ctx.packageManager.getPackageInfo(p, 0) }.isSuccess
    }
}
