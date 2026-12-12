package com.github.tvbox.kt.util

import android.os.Handler
import android.os.Looper
import android.view.View

/**
 * 防连点工具,Kotlin 移植(与旧版 FastClickCheckUtil 一致:遥控 OK 键连点会导致误操作)。
 */
object FastClickCheckUtil {
    // check() 位于播放控制/直播遥控的高频点击路径,原实现每次都新建 Handler 实例:
    // 一是每次点击产生对象分配与 Looper 绑定开销,二是无参 Handler() 绑定到调用线程,
    // 一旦从非主线程调用会抛 "Can't create handler inside thread that has not called Looper.prepare()"。
    // 复用单例主线程 Handler,既消除分配又与 UI 更新的线程语义一致。
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * 相同视图点击必须间隔 0.5s 才能有效
     */
    fun check(view: View) {
        check(view, 500)
    }

    /**
     * 设置间隔点击规则,配置间隔点击时长
     */
    fun check(view: View, mills: Int) {
        view.isClickable = false
        mainHandler.postDelayed({ view.isClickable = true }, mills.toLong())
    }
}
