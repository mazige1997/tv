package com.github.tvbox.kt.ui.compose

import androidx.compose.runtime.Composable

/**
 * Single theme entry point for every Compose screen.
 *
 * The former Material3 / tv-material3 themes have been replaced with Miuix;
 * see [com.github.tvbox.kt.ui.miuix.AppTheme] for the Miuix theme definition.
 */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    com.github.tvbox.kt.ui.miuix.AppTheme(content)
}

@Composable
fun MobileTheme(content: @Composable () -> Unit) = AppTheme(content)

@Composable
fun TvTheme(content: @Composable () -> Unit) = AppTheme(content)
