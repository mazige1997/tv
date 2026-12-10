package com.github.tvbox.kt.player.controller

import android.content.Context
import android.view.MotionEvent
import com.github.tvbox.kt.R

/**
 * 直播控制器,Kotlin 移植(与旧版 LiveController 一致)。
 * 加载/暂停/滑动浮层由基类 BaseController 通过 tag 统一管理,本类无需重复持有。
 */
class LiveController(context: Context) : BaseController(context) {

    private val minFlingDistance = 100 // 最小识别距离
    private val minFlingVelocity = 10 // 最小识别速度

    override fun getLayoutId(): Int {
        return R.layout.player_live_control_view
    }

    interface LiveControlListener {
        fun singleTap(): Boolean

        fun longPress()

        fun playStateChanged(playState: Int)

        fun changeSource(direction: Int)
    }

    private var listener: LiveControlListener? = null

    fun setListener(listener: LiveControlListener?) {
        this.listener = listener
    }

    override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
        if (listener!!.singleTap()) return true
        return super.onSingleTapConfirmed(e)
    }

    override fun onLongPress(e: MotionEvent) {
        listener!!.longPress()
        super.onLongPress(e)
    }

    override fun onPlayStateChanged(playState: Int) {
        super.onPlayStateChanged(playState)
        listener!!.playStateChanged(playState)
    }

    override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
        if (e1 == null) return false
        if (e1.x - e2.x > minFlingDistance && Math.abs(velocityX) > minFlingVelocity) {
            listener!!.changeSource(-1) // 左滑
        } else if (e2.x - e1.x > minFlingDistance && Math.abs(velocityX) > minFlingVelocity) {
            listener!!.changeSource(1) // 右滑
        } else if (e1.y - e2.y > minFlingDistance && Math.abs(velocityY) > minFlingVelocity) {
        } else if (e2.y - e1.y > minFlingDistance && Math.abs(velocityY) > minFlingVelocity) {
        }
        return false
    }
}
