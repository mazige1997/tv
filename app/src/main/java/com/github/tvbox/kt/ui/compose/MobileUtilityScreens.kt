package com.github.tvbox.kt.ui.compose

import android.graphics.Bitmap
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import com.github.tvbox.kt.ui.miuix.Button
import com.github.tvbox.kt.ui.miuix.ExperimentalMaterial3Api
import com.github.tvbox.kt.ui.miuix.Icon
import com.github.tvbox.kt.ui.miuix.IconButton
import com.github.tvbox.kt.ui.miuix.LinearProgressIndicator
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.OutlinedButton
import com.github.tvbox.kt.ui.miuix.Scaffold
import com.github.tvbox.kt.ui.miuix.Surface
import com.github.tvbox.kt.ui.miuix.Text
import com.github.tvbox.kt.ui.miuix.TopAppBar
import com.github.tvbox.kt.ui.miuix.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.kt.util.PlatformInput
import java.io.File

@Composable
fun AdaptiveTransferScreen(
    qrBitmap: Bitmap?,
    address: String,
    progress: Int,
    status: String,
    files: List<File>,
    onOpenFile: (File) -> Unit,
    onDeleteFile: (File) -> Unit
) {
    if (PlatformInput.isTv) {
        TransferScreen(qrBitmap, address, progress, status, files, onOpenFile, onDeleteFile)
    } else {
        MobileTransferScreen(qrBitmap, address, progress, status, files, onOpenFile, onDeleteFile)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileTransferScreen(
    qrBitmap: Bitmap?,
    address: String,
    progress: Int,
    status: String,
    files: List<File>,
    onOpenFile: (File) -> Unit,
    onDeleteFile: (File) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = { Text("文件传输") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "qr") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MobileQrImage(qrBitmap)
                    SelectionContainer {
                        Text(
                            text = address,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            item(key = "progress") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = progress.coerceIn(0, 100) / 100f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "files-header") {
                MobileSectionHeader("已上传文件", "${files.size} 个文件")
            }
            if (files.isEmpty()) {
                item(key = "empty") {
                    MobileEmptyState(title = "暂无文件", message = "通过网页上传的文件会显示在这里")
                }
            } else {
                items(files, key = { it.absolutePath }) { file ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(vertical = 12.dp)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mobileReadableSize(file.length()),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = { onOpenFile(file) }) { Text("打开") }
                            IconButton(onClick = { onDeleteFile(file) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "删除文件")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdaptivePushScreen(
    qrBitmap: Bitmap?,
    address: String,
    onPushClipboard: () -> Unit
) {
    if (PlatformInput.isTv) {
        PushScreen(qrBitmap, address, onPushClipboard)
    } else {
        MobilePushScreen(qrBitmap, address, onPushClipboard)
    }
}

@Composable
private fun MobilePushScreen(
    qrBitmap: Bitmap?,
    address: String,
    onPushClipboard: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "推送到电视",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "扫描二维码，或在浏览器中打开地址后上传内容",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            MobileQrImage(qrBitmap)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                SelectionContainer {
                    Text(
                        text = address,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Button(onClick = onPushClipboard, modifier = Modifier.fillMaxWidth()) {
                Text("推送剪贴板内容")
            }
        }
    }
}

@Composable
private fun MobileQrImage(bitmap: Bitmap?) {
    Box(
        modifier = Modifier
            .size(240.dp)
            .background(Color.White, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        AndroidView(
            factory = { context ->
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = "二维码"
                }
            },
            update = { it.setImageBitmap(bitmap) },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun mobileReadableSize(size: Long): String {
    return when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> "${size / 1024} KB"
        else -> "${size / (1024 * 1024)} MB"
    }
}
