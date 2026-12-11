package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 全端共用小构件：全部直接构建在 Miuix 组件之上。
 * 屏幕与对话框只引用本文件或 Miuix 原生组件，不再依赖兼容桥接层。
 */

/** chip 统一配色：选中态 primaryContainer，未选中 surfaceContainer。 */
@Composable
private fun chipColors(selected: Boolean): ButtonColors {
    val colors = MiuixTheme.colorScheme
    return ButtonColors(
        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
        disabledColor = colors.disabledOnSurface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceContainer,
        disabledContentColor = colors.disabledOnSurface,
    )
}

/** 筛选/分类 chip：选中态用 primaryContainer 底色，未选中用 surfaceContainer。 */
@Composable
fun AppChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 12.dp,
        minWidth = 0.dp,
        minHeight = 36.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = chipColors(selected),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceContainer,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/** 焦点型筛选 chip（TV 分类/筛选栏）：Miuix Button 承载，选中态用 primaryContainer。 */
@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 12.dp,
        minWidth = 0.dp,
        minHeight = 0.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        colors = chipColors(selected),
        content = content,
    )
}

/** 未定进度加载指示。 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.primary,
) {
    InfiniteProgressIndicator(modifier = modifier, color = color)
}

/** 统一的确认/主操作按钮。 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = if (primary) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonColors(
                color = colors.secondaryVariant,
                disabledColor = colors.disabledSecondaryVariant,
                contentColor = colors.onSecondaryVariant,
                disabledContentColor = colors.disabledOnSecondaryVariant,
            )
        },
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.button,
            color = if (primary) colors.onPrimary else colors.onSecondaryVariant,
            maxLines = 1,
        )
    }
}

/** 次级/描边按钮：透明底 + 主题前景，用于“收藏”“打开”等操作。 */
@Composable
fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            contentColor = colors.primary,
            disabledContentColor = colors.disabledOnSurface,
        ),
        content = content,
    )
}

/** 文字按钮：Miuix TextButton 的字符串标题重载，供原 Material3 调用点使用。 */
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MiuixTheme.colorScheme.primary,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = color,
            disabledColor = Color.Transparent,
            disabledTextColor = MiuixTheme.colorScheme.disabledOnSurface,
        ),
    )
}

/**
 * 移动端顶栏：Miuix 文本 + 主题色，保留站点名/时间可点击的原有交互。
 * Miuix 原生 TopAppBar 的 title 只接受字符串，这里保留可组合标题的能力。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    containerColor: Color = MiuixTheme.colorScheme.background,
    titleColor: Color = MiuixTheme.colorScheme.onBackground,
    subtitleColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationIcon()
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onTitleClick != null) {
                        Modifier.combinedClickable(
                            role = Role.Button,
                            onClick = onTitleClick,
                            onLongClick = onTitleLongClick,
                        )
                    } else Modifier
                ),
        ) {
            Text(
                text = title,
                style = AppType.pageTitle(),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/**
 * 为列表生成稳定的 Compose key：相同标识按出现次序追加序号后缀，保证 key 唯一且跨重组稳定。
 * 各列表页统一复用，避免每处重复实现"拼接标识 + 去重计数"逻辑。
 */
internal fun <T> buildStableKeys(items: List<T>, identity: (T) -> String): List<String> {
    val bases = items.map(identity)
    val totals = HashMap<String, Int>()
    bases.forEach { totals[it] = (totals[it] ?: 0) + 1 }
    val seen = HashMap<String, Int>()
    return bases.map { base ->
        val occurrence = seen[base] ?: 0
        seen[base] = occurrence + 1
        if ((totals[base] ?: 0) > 1) "$base\u0002$occurrence" else base
    }
}
