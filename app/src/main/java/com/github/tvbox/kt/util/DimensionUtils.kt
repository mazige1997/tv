package com.github.tvbox.kt.util

import android.content.Context
import kotlin.math.roundToInt

object DimensionUtils {
    @JvmStatic
    fun dialogWidth(context: Context, value: Float): Int {
        val desired = dp2px(context, value)
        if (!PlatformInput.touchEnabled) return desired
        val margin = (16f * context.resources.displayMetrics.density).roundToInt() * 2
        val maxWidth = (context.resources.displayMetrics.widthPixels - margin).coerceAtLeast(1)
        return desired.coerceAtMost(maxWidth)
    }

    /** dp→px：已移除 AndroidAutoSize，统一用系统 density 换算（数值来自原 mm 设计值，语义等价 dp）。 */
    @JvmStatic
    fun dp2px(context: Context, value: Float): Int {
        return (value * context.resources.displayMetrics.density).roundToInt()
    }
}
