package com.github.tvbox.kt.ui.dialog

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.github.tvbox.kt.ui.miuix.FilterChip
import com.github.tvbox.kt.ui.miuix.FilterChipDefaults
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.ui.compose.TvColors

/**
 * 全屏播放时的选集面板:横屏网格列出当前线路全部集,当前集高亮。
 * 只负责"选",选完由宿主走 onSeriesSelected(切集且保持全屏)。
 */
class EpisodePickerDialog(
    context: Context,
    private val flagName: String,
    private val names: List<String>,
    private val currentIndex: Int,
    private val onSelect: (Int) -> Unit
) : ComposeDialog(context) {

    /** 横屏全屏面板,由 ComposeDialog 的 fullscreen 布局路径渲染。 */
    override val fullscreen: Boolean = true

    @Composable
    override fun Content() {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp)
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    text = "选集",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TvColors.GroupTitle
                )
                Text(
                    text = "  $flagName · 共${names.size}集",
                    style = MaterialTheme.typography.labelLarge,
                    color = TvColors.HintText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                DialogButton("关闭", { dismiss() }, primary = false)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(names, key = { index, name -> "$index\u0001$name" }) { index, name ->
                    val selected = index == currentIndex
                    FilterChip(
                        selected = selected,
                        onClick = {
                            dismiss()
                            onSelect(index)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = TvColors.PanelElevated,
                            labelColor = TvColors.RowText,
                            selectedContainerColor = TvColors.Accent,
                            selectedLabelColor = androidx.compose.ui.graphics.Color(0xFF003C36)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        label = {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                }
            }
        }
    }
}
