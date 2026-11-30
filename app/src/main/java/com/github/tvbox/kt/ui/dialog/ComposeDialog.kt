package com.github.tvbox.kt.ui.dialog

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.util.PlatformInput

/**
 * Compose 版 Dialog 基类。
 *
 * 继承 BaseDialog，保留沉浸式、防泄漏、刘海适配与.show() 的 FLAG_NOT_FOCUSABLE 处理；
 * 内容区改为 ComposeView 渲染。统一使用基于项目 TvColors 的 M3 深色主题——
 * 因为 AppTheme 在 TV 端只套了 androidx.tv.material3.MaterialTheme，
 * 直接放 M3 组件会拿到默认紫色主题，与项目青色视觉不一致。
 *
 * 子类只需实现 [Content]，并照常使用构造函数参数 / setter 保存状态，
 * 状态字段用 mutableStateOf 即可在 show() 前被 setter 修改、show() 后由 Composition 读取。
 */
abstract class ComposeDialog(
    context: Context,
    style: Int = R.style.CustomDialogStyle
) : BaseDialog(context, style) {

    /**
     * 面板外层是否可滚动。内部含 LazyColumn 的子类必须覆写为 false，
     * 避免同向嵌套滚动抛异常。
     */
    protected open val scrollable: Boolean = true

    /**
     * 全屏弹窗（如筛选、选集）：跳过 480dp 面板包装与 mobile 宽度限制，
     * 由子类 Content() 自己铺满并控制布局。
     */
    protected open val fullscreen: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bindViewTreeOwners()
        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                DialogTheme {
                    if (this@ComposeDialog.fullscreen) {
                        Content()
                    } else {
                        DialogSurface(scrollable = this@ComposeDialog.scrollable) { Content() }
                    }
                }
            }
        }
        setContentView(view)

        // mobile 竖屏：宽度为屏宽 92%、上限 480dp；TV 端由 DialogSurface 固定 480dp。
        if (!PlatformInput.isTv && !fullscreen) {
            window?.let { w ->
                val dm = context.resources.displayMetrics
                val width = minOf((dm.widthPixels * 0.92f).toInt(), (480 * dm.density).toInt())
                w.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            }
        }
    }

    /**
     * Dialog 的 Window 不在 Activity 的 View 树里，ComposeView 首次 attach 时
     * 找不到 ViewTreeLifecycleOwner 会直接抛 IllegalStateException。
     *
     * 通过反射把宿主 Activity 作为 lifecycle/savedstate owner 绑定到 Dialog decorView。
     * 之所以用反射：项目的 app 编译类路径被 lifecycle-extensions:2.2.0 锁在旧版
     * lifecycle-runtime，直接 import ViewTreeLifecycleOwner 会 Unresolved reference；
     * 但运行时 Compose 依赖的是新版（Activity 内的 ComposeView 能正常工作即证明），
     * 因此运行时反射一定找得到这两个类。这样编译期零依赖，运行期行为与官方一致。
     */
    private fun bindViewTreeOwners() {
        val decorView = window?.decorView ?: return
        val activity = findActivity(context) ?: return
        setViewTreeOwner(decorView, activity, "androidx.lifecycle.ViewTreeLifecycleOwner")
        setViewTreeOwner(decorView, activity, "androidx.savedstate.ViewTreeSavedStateRegistryOwner")
    }

    /**
     * 等价于 ViewTreeXxxOwner.set(view, activity)，但 owner 类型用反射匹配，
     * 避免 app 编译类路径需要 LifecycleOwner / SavedStateRegistryOwner 的显式符号。
     */
    private fun setViewTreeOwner(view: View, activity: Activity, ownerHolderClass: String) {
        try {
            val holder = Class.forName(ownerHolderClass)
            // 找到 set(View, Owner) 中 Owner 能被当前 activity 赋值的方法。
            val setter = holder.declaredMethods.firstOrNull { m ->
                m.name == "set" &&
                    m.parameterTypes.size == 2 &&
                    m.parameterTypes[0] == View::class.java &&
                    m.parameterTypes[1].isInstance(activity)
            } ?: return
            setter.isAccessible = true
            setter.invoke(null, view, activity)
        } catch (t: Throwable) {
            // 运行时类缺失时静默降级，避免把原本可工作的弹窗变成崩溃。
            Log.w("ComposeDialog", "bind view tree owner failed: $ownerHolderClass", t)
        }
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return current as? Activity
    }

    /** 面板内容，由子类实现。外层已套 [DialogSurface] 的 padding。 */
    @Composable
    abstract fun Content()
}

private val DialogColors = darkColorScheme(
    primary = TvColors.Accent,
    onPrimary = Color(0xFF003C36),
    primaryContainer = Color(0xFF00594F),
    onPrimaryContainer = Color(0xFF8CFCEA),
    secondary = TvColors.GroupTitle,
    onSecondary = Color(0xFF00363B),
    surface = TvColors.PanelIdle,
    onSurface = TvColors.RowText,
    surfaceVariant = TvColors.PanelElevated,
    onSurfaceVariant = TvColors.HintText,
    background = TvColors.ScreenBg,
    onBackground = TvColors.RowText,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
private fun DialogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DialogColors, content = content)
}

/**
 * 统一面板：TV 固定 480dp，mobile 跟随窗口宽度；圆角 + 描边 + padding。
 * [scrollable] 默认为 true，供纯文本面板使用；内部含 LazyColumn 的面板必须传 false，
 * 否则同向嵌套滚动会抛异常。
 */
@Composable
private fun DialogSurface(scrollable: Boolean = true, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val widthModifier = if (PlatformInput.isTv) Modifier.width(480.dp) else Modifier.fillMaxWidth()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxHeight = if (screenHeightDp > 0) {
        minOf(600.dp, screenHeightDp.dp * 0.9f)
    } else {
        600.dp
    }
    var modifier = widthModifier
        .wrapContentHeight()
        .heightIn(max = maxHeight)
        .clip(shape)
        .background(TvColors.PanelIdle)
        .border(1.dp, TvColors.StrokeIdle, shape)
        .padding(20.dp)
    if (scrollable) modifier = modifier.verticalScroll(rememberScrollState())
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        content()
    }
}

@Composable
fun DialogTitle(text: String) {
    Text(
        text = text,
        color = TvColors.GroupTitle,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
fun DialogText(text: String, hint: Boolean = false) {
    Text(
        text = text,
        color = if (hint) TvColors.HintText else TvColors.RowText,
        style = MaterialTheme.typography.bodyMedium
    )
}

/**
 * 统一按钮：pressed / focused 时描边高亮，TV 遥控器与 mobile 触控共用。
 * focusable 由 Button 自带，无需额外 modifier。
 */
@Composable
fun DialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = true,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    var baseModifier = modifier
        .height(48.dp)
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) baseModifier = baseModifier.focusRequester(focusRequester)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = baseModifier,
        shape = RoundedCornerShape(8.dp),
        border = if (focused) BorderStroke(2.dp, TvColors.RowText) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) TvColors.Accent else TvColors.PanelElevated,
            contentColor = if (primary) Color(0xFF003C36) else TvColors.RowText,
            disabledContainerColor = TvColors.PanelElevated,
            disabledContentColor = TvColors.HintText
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** 带标签的单行输入框，ImeAction 与 keyboardOptions 由调用方指定。 */
@Composable
fun DialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    focusRequester: FocusRequester? = null,
    keyboardActions: KeyboardActions? = null
) {
    var modifier = Modifier.fillMaxWidth()
    if (focusRequester != null) modifier = modifier.focusRequester(focusRequester)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        placeholder = placeholder?.let {
            { Text(it, color = TvColors.HintText, style = MaterialTheme.typography.bodyMedium) }
        },
        singleLine = true,
        maxLines = 1,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = keyboardActions ?: KeyboardActions.Default
    )
}
