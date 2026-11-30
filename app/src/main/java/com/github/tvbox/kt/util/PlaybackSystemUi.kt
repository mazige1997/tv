package com.github.tvbox.kt.util

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.ViewCompat
import java.util.Collections
import java.util.WeakHashMap

object PlaybackSystemUi {
    private val fullscreenActivities = Collections.newSetFromMap(WeakHashMap<Activity, Boolean>())

    fun isFullscreen(activity: Activity): Boolean = fullscreenActivities.contains(activity)

    fun enter(activity: Activity) {
        if (!PlatformInput.touchEnabled) return
        fullscreenActivities.add(activity)
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.hide(WindowInsetsCompat.Type.systemBars())
        ViewCompat.requestApplyInsets(activity.window.decorView)
    }

    fun exit(activity: Activity) {
        if (!PlatformInput.touchEnabled) return
        fullscreenActivities.remove(activity)
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
        ViewCompat.requestApplyInsets(activity.window.decorView)
    }
}
