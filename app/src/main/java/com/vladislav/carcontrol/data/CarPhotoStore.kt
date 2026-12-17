package com.vladislav.carcontrol.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/** Своё фото машины для главного экрана. PNG сохраняем как есть — с прозрачным фоном, если он был. */
object CarPhotoStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "car.png")

    fun exists(ctx: Context) = file(ctx).exists()

    fun load(ctx: Context, maxSide: Int = 2000): Bitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Уменьшаем до 2000 px по большей стороне, прозрачность сохраняется (PNG). */
    fun save(ctx: Context, uri: Uri): Boolean = runCatching {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 2000) sample *= 2
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return false
        val scale = minOf(1f, 2000f / maxOf(src.width, src.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
        file(ctx).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        true
    }.getOrDefault(false)

    fun remove(ctx: Context) { file(ctx).delete() }

    /** Рендер с прозрачным фоном показываем как есть, обычное фото — со скруглёнными углами. */
    fun isTransparent(b: Bitmap): Boolean =
        b.hasAlpha() && (android.graphics.Color.alpha(b.getPixel(0, 0)) < 250 ||
            android.graphics.Color.alpha(b.getPixel(b.width - 1, b.height - 1)) < 250)
}
