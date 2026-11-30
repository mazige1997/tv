package com.github.tvbox.kt.util

import android.content.Context
import me.jessyan.autosize.utils.AutoSizeUtils
import kotlin.math.roundToInt

object DimensionUtils {
    @JvmStatic
    fun dialogWidth(context: Context, value: Float): Int {
        val desired = mm2px(context, value)
        if (!PlatformInput.touchEnabled) return desired
        val margin = (16f * context.resources.displayMetrics.density).roundToInt() * 2
        val maxWidth = (context.resources.displayMetrics.widthPixels - margin).coerceAtLeast(1)
        return desired.coerceAtMost(maxWidth)
    }

    @JvmStatic
    fun mm2px(context: Context, value: Float): Int {
        return if (PlatformInput.touchEnabled) {
            (value * context.resources.displayMetrics.density).roundToInt()
        } else {
            AutoSizeUtils.mm2px(context, value)
        }
    }
}
