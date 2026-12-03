package com.trucca.alarm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgColor = Color(0xFF0B1630)
val CardColor = Color(0x1AFFFFFF)
val CardBorder = Color(0x38FFFFFF)
val Accent = Color(0xFF6AA8FF)

@Composable
fun ClaudeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = BgColor,
            surface = Color(0xFF12224A),
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}
