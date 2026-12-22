package com.jimmyyuyao.drivinglicensecn

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import com.tencent.kuikly.core.render.android.adapter.HRImageLoadOption
import com.tencent.kuikly.core.render.android.adapter.IKRImageAdapter
import java.io.IOException
import java.util.concurrent.Executors

/** Decode bundled artwork off the UI thread. No network or storage permission is needed. */
internal class StudyImages(private val context: Context) : IKRImageAdapter {
    // Kuikly 2.22.0 requires this abstract overload and forwards imageParams requests to it.
    @Suppress("OVERRIDE_DEPRECATION")
    override fun fetchDrawable(imageLoadOption: HRImageLoadOption, callback: (Drawable?) -> Unit) {
        val path = imageLoadOption.src.removePrefix("assets://")
        if (path !in artwork && !figure.matches(path)) return callback(null)
        decoder.execute {
            val image = try {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            } catch (_: IOException) {
                null
            }
            main.post { callback(image?.let { BitmapDrawable(context.resources, it) }) }
        }
    }

    private companion object {
        val artwork = setOf("home/jiangsu.png", "home/jiangsu-night.png")
        val figure = Regex("bank/[A-Za-z0-9_-]+[.]png")
        val decoder = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
    }
}
