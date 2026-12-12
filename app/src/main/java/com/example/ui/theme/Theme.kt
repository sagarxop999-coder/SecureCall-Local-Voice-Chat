package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SecureCallColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = ColorTokens.PrimaryContainer,
    onPrimaryContainer = CyanPulse,
    secondary = NeonPurple,
    onSecondary = PureWhite,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = SoftViolet,
    tertiary = CyanPulse,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = DeepSpace,
    onSurface = PureWhite,
    surfaceVariant = CardSlate,
    onSurfaceVariant = MutedSilver,
    surfaceContainer = CardSlate,
    surfaceContainerHigh = ElevatedSlate,
    outline = BorderSlate,
    outlineVariant = ColorTokens.OutlineSubtle,
    error = DangerCrimson,
    onError = PureWhite
)

private object ColorTokens {
    val PrimaryContainer = androidx.compose.ui.graphics.Color(0xFF102A56)
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFF281A4B)
    val OutlineSubtle = androidx.compose.ui.graphics.Color(0xFF1C263B)
}

val SecureCallShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SecureCallTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SecureCallColorScheme,
        typography = SecureCallTypography,
        shapes = SecureCallShapes,
        content = content
    )
}
