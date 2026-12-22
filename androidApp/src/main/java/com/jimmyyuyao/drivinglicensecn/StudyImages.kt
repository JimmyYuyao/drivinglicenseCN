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
    override fun fetchDrawable(option: HRImageLoadOption, callback: (Drawable?) -> Unit) {
        val path = option.src.removePrefix("assets://")
        if (path !in artwork) return callback(null)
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
        val decoder = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
    }
}
