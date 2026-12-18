package com.vplay.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0B0F17)
val InkElevated = Color(0xFF121A28)
val InkCard = Color(0xFF162032)
val InkOutline = Color(0xFF243149)
val Mint = Color(0xFF5EEAD4)
val MintDim = Color(0xFF2DD4BF)
val Sky = Color(0xFF7DD3FC)
val Amber = Color(0xFFFBBF24)
val Rose = Color(0xFFFB7185)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF9FB0C7)
val TextMuted = Color(0xFF6B7C93)

private val VPlayColors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Sky,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Amber,
    onTertiary = Color(0xFF451A03),
    background = Ink,
    onBackground = TextPrimary,
    surface = InkElevated,
    onSurface = TextPrimary,
    surfaceVariant = InkCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = InkCard,
    surfaceContainerHigh = Color(0xFF1B273C),
    surfaceContainerHighest = Color(0xFF22304A),
    outline = InkOutline,
    outlineVariant = Color(0xFF1C273B),
    error = Rose,
    onError = Color(0xFF4C0519),
)

@Composable
fun VPlayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VPlayColors,
        content = content,
    )
}
