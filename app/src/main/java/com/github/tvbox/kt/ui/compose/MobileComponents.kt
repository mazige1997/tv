package com.github.tvbox.kt.ui.compose

import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.kt.bean.Movie
import com.github.tvbox.kt.util.ImgUtil
import kotlin.math.roundToInt

@Composable
fun MobilePosterImage(
    name: String,
    pic: String?,
    modifier: Modifier,
    targetWidth: Dp,
    targetHeight: Dp
) {
    val density = LocalDensity.current
    val widthPx = with(density) { targetWidth.roundToPx().coerceIn(1, 2048) }
    val heightPx = with(density) { targetHeight.roundToPx().coerceIn(1, 1536) }
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        update = { view ->
            val key = MobilePosterRequestKey(pic, widthPx, heightPx, name)
            if (view.tag != key) {
                view.tag = key
                if (!pic.isNullOrBlank()) {
                    ImgUtil.loadCenterCrop(pic, view, 1, widthPx, heightPx, name)
                } else {
                    view.setImageDrawable(ImgUtil.createTextDrawable(name.ifBlank { "TVBox" }))
                }
            }
        },
        // Lazy 列表项离屏回收时主动取消在途请求，避免快速滚动堆积下载/解码任务。
        onRelease = { view -> ImgUtil.clear(view) },
        modifier = modifier
    )
}

private data class MobilePosterRequestKey(
    val pic: String?,
    val width: Int,
    val height: Int,
    val name: String
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MobileVideoCard(
    video: Movie.Video,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    deleteMode: Boolean = false,
    featured: Boolean = false
) {
    MobileMediaCard(
        name = video.name.orEmpty(),
        pic = video.pic,
        badge = video.year.takeIf { it > 0 }?.toString().orEmpty(),
        note = video.note,
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        deleteMode = deleteMode,
        featured = featured
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MobileMediaCard(
    name: String,
    pic: String?,
    badge: String,
    note: String?,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    deleteMode: Boolean = false,
    featured: Boolean = false
) {
    val displayName = name.ifBlank { "未命名" }
    val displayNote = note.orEmpty()
    val description = listOf(displayName, displayNote).filter { it.isNotBlank() }.joinToString("，")
    // 按压缩放反馈:主流视频 App 卡片的标准手感,spring 回弹更自然。
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mediaCardScale"
    )
    Surface(
        shape = RoundedCornerShape(TvSpec.CornerMd),
        color = MiuixTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(TvSpec.CornerMd))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = description }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            MobilePosterImage(
                name = displayName,
                pic = pic,
                modifier = Modifier.fillMaxSize(),
                targetWidth = 320.dp,
                targetHeight = if (featured) 240.dp else 480.dp
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                            startY = 0f,
                            endY = Float.POSITIVE_INFINITY
                        )
                    )
            )
            if (badge.isNotBlank()) {
                Text(
                    text = badge,
                    style = MiuixTheme.textStyles.footnote2,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(if (featured) 16.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (displayNote.isNotBlank()) {
                    Text(
                        text = displayNote,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = displayName,
                    style = if (featured) AppType.sectionTitle() else AppType.cardTitle(),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (deleteMode) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "删除",
                        style = AppType.sectionTitle(),
                        color = MiuixTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun MobileSectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = title,
            style = AppType.sectionTitle(),
            color = MiuixTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
fun MobileLoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        InfiniteProgressIndicator(modifier = Modifier.size(36.dp), color = MiuixTheme.colorScheme.primary)
    }
}

@Composable
fun MobileEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = AppType.sectionTitle(),
            color = MiuixTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
        if (actionText != null && onAction != null) {
            Button(onClick = onAction) { Text(actionText) }
        }
    }
}
