package com.github.tvbox.kt.ui.activity

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.FrameLayout
import android.widget.SeekBar

/**
 * 直播页视图代理层。
 *
 * 直播页原为 3431 行命令式 View 代码。为"用 Compose + Miuix 重写 UI"同时
 * 完整保留业务逻辑,这里用一组轻量代理对象替换原 TextView/ImageView/RecyclerView/
 * Adapter 字段:业务代码里 `view.text = x` / `view.visibility = VISIBLE` /
 * `adapter.setNewData(list)` 等写法保持不变,代理内部把变化写入 Compose 状态,
 * 由 [com.github.tvbox.kt.ui.compose.LivePlayScreen] 订阅重组。
 *
 * 注意:不要用 `var` 属性去生成与手写方法同名的 JVM 签名。Kotlin 的 `var visibility`
 * 会生成 setVisibility(I),若再手写 `fun setVisibility(Int)` 就会 platform declaration clash。
 * 因此凡是需要自定义 setter 逻辑的,一律用私有 backing 字段 + 显式方法/属性。
 */
open class LiveViewProxy(
    private val onVisible: ((Boolean) -> Unit)? = null,
    initialVisible: Boolean = false,
) {
    private var _visibility: Int = if (initialVisible) View.VISIBLE else View.INVISIBLE

    /** 业务侧统一用属性式 `view.visibility = View.VISIBLE`。 */
    var visibility: Int
        get() = _visibility
        set(value) {
            _visibility = value
            onVisible?.invoke(value == View.VISIBLE)
        }

    open fun requestFocus() {}

    fun post(action: Runnable): Boolean { action.run(); return true }

    /** 原代码用于布局稳定后的延迟聚焦;Compose 无此概念,直接执行。 */
    fun postDelayed(action: Runnable, delayMillis: Long): Boolean { action.run(); return true }

    open fun setOnClickListener(l: View.OnClickListener?) {}

    open fun setOnKeyListener(l: View.OnKeyListener?) {}

    var layoutParams: FrameLayout.LayoutParams = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.WRAP_CONTENT,
    )
}

/** 文本代理:text/visibility 写入状态。 */
class LiveTextProxy(
    private val onText: ((String) -> Unit)? = null,
    onVisible: ((Boolean) -> Unit)? = null,
    initialVisible: Boolean = false,
) : LiveViewProxy(onVisible, initialVisible) {
    private var _text: CharSequence = ""

    /** 业务侧统一用属性式 `view.text = "xxx"`;setter 兼容可空值。 */
    var text: CharSequence
        get() = _text
        set(value) {
            _text = value
            onText?.invoke(value.toString())
        }
}

/** 图片代理:bitmap / visibility / background 写入状态,其余为无害桩。 */
class LiveImageProxy(
    private val onBitmap: ((Bitmap?) -> Unit)? = null,
    onVisible: ((Boolean) -> Unit)? = null,
    initialVisible: Boolean = false,
) : LiveViewProxy(onVisible, initialVisible) {
    var background: Drawable? = null
    fun setImageBitmap(b: Bitmap?) { onBitmap?.invoke(b) }
    fun setImageDrawable(d: Drawable?) {}
    fun setImageResource(res: Int) {}
    fun setBackgroundResource(res: Int) {}
    fun setBackgroundColor(color: Int) {}
}

/** SeekBar 代理:progress/max 写入状态。 */
class LiveSeekBarProxy(
    private val onProgress: ((Int) -> Unit)? = null,
    private val onMax: ((Int) -> Unit)? = null,
    onVisible: ((Boolean) -> Unit)? = null,
    initialVisible: Boolean = false,
) : LiveViewProxy(onVisible, initialVisible) {
    var progress: Int = 0
        set(value) {
            field = value
            onProgress?.invoke(value)
        }
    var max: Int = 100
        set(value) {
            field = value
            onMax?.invoke(value)
        }
    fun setOnSeekBarChangeListener(l: SeekBar.OnSeekBarChangeListener?) {}
}

/** 列表容器代理:滚动/焦点请求转 state,其余为无害桩。 */
class LiveListProxy(
    private val onScroll: ((Int) -> Unit)? = null,
    onVisible: ((Boolean) -> Unit)? = null,
    initialVisible: Boolean = false,
) : LiveViewProxy(onVisible, initialVisible) {
    var layoutManager: Any? = null
    val isScrolling: Boolean get() = false
    val isComputingLayout: Boolean get() = false

    fun setHasFixedSize(b: Boolean) {}
    fun setAdapter(a: Any?) {}
    fun addOnScrollListener(l: Any?) {}
    fun setOnItemListener(l: Any?) {}
    fun setOnItemClickListener(l: Any?) {}
    fun setSelection(i: Int) { onScroll?.invoke(i) }
    fun setSelectedPosition(i: Int) {}
    fun scrollToPosition(i: Int) { onScroll?.invoke(i) }
    fun smoothScrollToPosition(i: Int) { onScroll?.invoke(i) }
    fun clearFocus() {}
    fun findViewHolderForAdapterPosition(i: Int): ViewHolderProxy? = null
}

/** TvRecyclerView ViewHolder 桩。 */
class ViewHolderProxy {
    val itemView: LiveViewProxy = LiveViewProxy()
}

/**
 * 通用适配器代理,持有业务数据并回调 state。
 * 泛型 T 保持与业务一致(List<Epginfo> / List<LiveChannelItem> 等),确保类型安全。
 *
 * selected/focused 索引一律用私有字段 + 显式方法暴露,避免 `var` 属性自动生成的
 * getXxx()/setXxx(I) 与手写方法产生 JVM 签名冲突。业务侧原本就只调用方法式。
 */
class LiveAdapterProxy<T>(
    private val onData: ((List<T>) -> Unit)? = null,
    private val onSelected: ((Int) -> Unit)? = null,
    private val onFocused: ((Int) -> Unit)? = null,
    private val onCanBack: ((Boolean) -> Unit)? = null,
) {
    var data: MutableList<T> = ArrayList()
        private set

    private var selectedGroupIndex: Int = -1
    private var selectedChannelIndex: Int = -1
    private var selectedEpgIndex: Int = -1
    private var selectedItemIndex: Int = -1
    private var selectedIndex: Int = -1

    private var focusedGroupIndex: Int = -1
    private var focusedChannelIndex: Int = -1
    private var focusedEpgIndex: Int = -1
    private var focusedItemIndex: Int = -1

    fun setNewData(list: List<T>?) {
        data = ArrayList(list ?: emptyList())
        onData?.invoke(data)
    }

    fun addData(item: T) {
        data.add(item)
        onData?.invoke(data)
    }

    fun getItem(i: Int): T? = data.getOrNull(i)
    fun isEmpty(): Boolean = data.isEmpty()

    fun setSelectedGroupIndex(i: Int) { selectedGroupIndex = i; onSelected?.invoke(i) }
    fun getSelectedGroupIndex(): Int = selectedGroupIndex
    fun setSelectedChannelIndex(i: Int) { selectedChannelIndex = i; onSelected?.invoke(i) }
    fun getSelectedChannelIndex(): Int = selectedChannelIndex
    fun setSelectedEpgIndex(i: Int) { selectedEpgIndex = i; onSelected?.invoke(i) }
    fun getSelectedEpgIndex(): Int = selectedEpgIndex
    fun setSelectedItemIndex(i: Int) { selectedItemIndex = i; onSelected?.invoke(i) }
    fun getSelectedItemIndex(): Int = selectedItemIndex
    fun setSelectedIndex(i: Int) { selectedIndex = i; onSelected?.invoke(i) }
    fun getSelectedIndex(): Int = selectedIndex

    fun setFocusedGroupIndex(i: Int) { focusedGroupIndex = i; onFocused?.invoke(i) }
    fun getFocusedGroupIndex(): Int = focusedGroupIndex
    fun setFocusedChannelIndex(i: Int) { focusedChannelIndex = i; onFocused?.invoke(i) }
    fun getFocusedChannelIndex(): Int = focusedChannelIndex
    fun setFocusedEpgIndex(i: Int) { focusedEpgIndex = i; onFocused?.invoke(i) }
    fun getFocusedEpgIndex(): Int = focusedEpgIndex
    fun setFocusedItemIndex(i: Int) { focusedItemIndex = i; onFocused?.invoke(i) }
    fun getFocusedItemIndex(): Int = focusedItemIndex

    fun selectItem(i: Int, selected: Boolean, focus: Boolean) {
        selectedItemIndex = i
        onSelected?.invoke(i)
    }

    fun canBack(b: Boolean) { onCanBack?.invoke(b) }
    fun setShiyiSelection(i: Int, selected: Boolean, time: String) {}
    fun notifyDataSetChanged() { onData?.invoke(data) }

    fun clearGroupState() {
        setSelectedGroupIndex(-1)
        setFocusedGroupIndex(-1)
        onData?.invoke(data)
    }

    fun findPositionByGroupIndex(groupIndex: Int): Int {
        // T 为 LiveSettingGroup 时按 groupIndex 查找;其它类型回退 -1
        return data.indexOfFirst { it is com.github.tvbox.kt.bean.LiveSettingGroup && it.groupIndex == groupIndex }
    }

    fun setOnItemClickListener(l: Any?) {}
}
