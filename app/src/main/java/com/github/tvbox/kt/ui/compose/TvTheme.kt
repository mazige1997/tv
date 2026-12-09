package com.github.tvbox.kt.ui.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Legacy TV typography / spacing / color scale.
 *
 * The Material3 theming from this file is now provided by Miuix
 * (see [com.github.tvbox.kt.ui.miuix.AppTheme]); only the shared design tokens
 * remain here so all screens keep compiling unchanged.
 */
object TvSpec {
    val Hero = 34.sp
    val Title = 24.sp
    val Heading = 20.sp
    val Section = 18.sp
    val Body = 16.sp
    val Value = 14.sp
    val Caption = 13.sp
    val Micro = 11.sp

    val CornerXs = 4.dp
    val CornerSm = 8.dp
    val CornerMd = 12.dp
    val CornerCard = 12.dp
    val CornerChip = 8.dp
    val CornerLg = 16.dp
    val CornerXl = 28.dp

    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp
    val SpaceXxl = 32.dp
    val ChipGap = 12.dp

    val TabMinWidth = 96.dp
    val TabMaxWidth = 160.dp
    val PageGutter = 48.dp
    val ContentGutter = 32.dp

    val PreviewWidth = 420.dp
    val PreviewHeight = 270.dp
    val PreviewInset = 20.dp
    val PosterWidth = 144.dp
    val PosterHeight = 216.dp
    val ChipHeight = 48.dp
    val ActionHeight = 48.dp
}

object TvDivider {
    val Line = Color(0x33FFFFFF)
}

object TvColors {
    val Accent = Color(0xFF02F8E1)
    val GroupTitle = Color(0xFF67E8F9)
    val ValueText = Color(0xFF9FE8FF)
    val RowText = Color(0xFFF5F7FA)
    val FocusStart = Color(0xFF123A4E)
    val FocusEnd = Color(0xFF0C1C28)
    val PanelIdle = Color(0xFF18232D)
    val PanelElevated = Color(0xFF1E2D38)
    val PanelStrong = Color(0xFF263946)
    val StrokeIdle = Color(0xFF34434F)
    val ScreenBg = Color(0xFF0B0F14)
    val BadgeBg = Color(0xCC0A1118)
    val DeleteMask = Color(0xAA000000)
    val HintText = Color(0xFFB8C4CF)
}
