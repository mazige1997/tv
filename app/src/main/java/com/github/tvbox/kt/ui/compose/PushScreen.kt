package com.github.tvbox.kt.ui.compose

import android.graphics.Bitmap
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.Text

@Composable
fun PushScreen(
    qrBitmap: Bitmap?,
    address: String,
    onPushClipboard: () -> Unit
) {
    TvAdaptiveLayout { metrics ->
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(scroll)
                    .widthIn(max = 720.dp)
                    .padding(metrics.contentPadding)
                    .padding(vertical = metrics.verticalGutter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Text(
                text = "推送到电视",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(TvSpec.SpaceSm))
            Text(
                text = "扫描二维码，或在浏览器中打开地址后上传内容",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp)
            )
            Spacer(modifier = Modifier.height(metrics.sectionGap))
            Box(
                modifier = Modifier
                    .size((metrics.height * 0.34f).coerceIn(180.dp, 280.dp))
                    .background(Color.White, RoundedCornerShape(TvSpec.CornerLg))
                    .padding(16.dp)
            ) {
                AndroidView(
                    factory = {
                        ImageView(it).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            contentDescription = "推送二维码"
                        }
                    },
                    update = { it.setImageBitmap(qrBitmap) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(TvSpec.SpaceLg))
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(TvSpec.CornerMd)
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = address,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(TvSpec.SpaceXl))
            TvActionButton(text = "推送剪贴板内容", onClick = onPushClipboard)
            }
        }
    }
}
