package com.github.tvbox.kt.util

import com.github.tvbox.kt.BuildConfig

object PlatformInput {
    val isTv: Boolean = BuildConfig.DEVICE_FORM == "tv"
    val touchEnabled: Boolean = !isTv
}
