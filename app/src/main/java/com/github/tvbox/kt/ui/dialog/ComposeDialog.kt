package com.github.tvbox.kt.ui.dialog

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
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
        // BaseDialog 继承 ComponentDialog,其 setContentView 已把自身的 lifecycle/savedstate/
        // viewModelStore owner 绑到 decorView,ComposeView 无需再手动找 ViewTreeLifecycleOwner。
        // 注意：ComposeView 自身有一个 public @Composable Content()。它内部会把 setContent
        // 传入的 lambda 再调一遍。如果这里的 setContent lambda 写在 ComposeView.apply{} 内，
        // ComposeView 会成为隐式接收者，裸写 Content() 会被解析成 ComposeView.Content()，
        // 从而重入同一个 lambda —— 无限递归直到 StackOverflowError（表现为所有弹窗秒退首页）。
        // 因此必须用 this@ComposeDialog.Content() 显式调用子类的抽象方法。
        val composeView = ComposeView(context)
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            DialogTheme {
                if (this@ComposeDialog.fullscreen) {
                    this@ComposeDialog.Content()
                } else {
                    DialogSurface(scrollable = this@ComposeDialog.scrollable) {
                        this@ComposeDialog.Content()
                    }
                }
            }
        }
        setContentView(composeView)

        // mobile 竖屏：宽度为屏宽 92%、上限 480dp；TV 端由 DialogSurface 固定 480dp。
        if (!PlatformInput.isTv && !fullscreen) {
            window?.let { w ->
                val dm = context.resources.displayMetrics
                val width = minOf((dm.widthPixels * 0.92f).toInt(), (480 * dm.density).toInt())
                w.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            }
        }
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
    // 弹窗面板出现时做 160ms 淡入 + 轻微放大,提升打开瞬间的观感。
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(durationMillis = 160)) }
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
        .graphicsLayer {
            alpha = appear.value
            val scale = 0.96f + 0.04f * appear.value
            scaleX = scale
            scaleY = scale
        }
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
    // 聚焦描边用颜色渐变而非 null/BorderStroke 切换,避免出现/消失时内容轻微跳动。
    val borderColor by animateColorAsState(
        targetValue = if (focused) TvColors.RowText else Color.Transparent,
        label = "dialogButtonBorder"
    )
    // min 高度而非固定高度:文字换行时按钮自动长高,永远不会把文字裁掉。
    var baseModifier = modifier
        .heightIn(min = 48.dp)
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) baseModifier = baseModifier.focusRequester(focusRequester)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = baseModifier,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, borderColor),
        // 默认 24dp 水平内边距太大,weight(1f) 等分时"本地点播"这类 4 字标签会被挤换行;
        // 收窄到 12dp 保证常规屏宽下单行放得下。
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) TvColors.Accent else TvColors.PanelElevated,
            contentColor = if (primary) Color(0xFF003C36) else TvColors.RowText,
            disabledContainerColor = TvColors.PanelElevated,
            disabledContentColor = TvColors.HintText
        )
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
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
