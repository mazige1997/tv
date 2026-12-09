package com.github.tvbox.kt.ui.compose

import android.graphics.Bitmap
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

@Composable
fun TransferScreen(
    qrBitmap: Bitmap?,
    address: String,
    progress: Int,
    status: String,
    files: List<File>,
    onOpenFile: (File) -> Unit,
    onDeleteFile: (File) -> Unit
) {
    TvAdaptiveLayout { metrics ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(metrics.contentPadding),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size((metrics.width * 0.20f).coerceIn(180.dp, 260.dp))
                        .background(
                            MiuixTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(TvSpec.CornerLg)
                        )
                        .padding(12.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                contentDescription = "传文件二维码"
                            }
                        },
                        update = { it.setImageBitmap(qrBitmap) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = address,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                TvLinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = status,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MiuixTheme.colorScheme.outline)
            )

            Column(
                modifier = Modifier
                    .weight(3f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = "已上传文件",
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                if (files.isEmpty()) {
                    TvEmptyState(
                        title = "暂无文件",
                        message = "通过网页上传的文件会显示在这里",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                MiuixTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(TvSpec.CornerLg)
                            )
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(files, key = { it.absolutePath }) { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceSm)
                            ) {
                                TvListItem(
                                    title = file.name,
                                    value = readable(file.length()),
                                    showArrow = true,
                                    onClick = { onOpenFile(file) },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onDeleteFile(file) },
                                    modifier = Modifier
                                        .width(88.dp)
                                        .height(TvSpec.ActionHeight)
                                        .tvPointerClickable(onClick = { onDeleteFile(file) }),
                                    cornerRadius = 50.dp,
                                    colors = ButtonColors(
                                        color = MiuixTheme.colorScheme.errorContainer,
                                        disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
                                        contentColor = MiuixTheme.colorScheme.onErrorContainer,
                                        disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
                                    ),
                                    insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "删除",
                                        style = MiuixTheme.textStyles.button,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readable(n: Long): String {
    return if (n < 1024) "$n B"
    else if (n < 1048576) (n / 1024).toString() + " KB"
    else (n / 1048576).toString() + " MB"
}
