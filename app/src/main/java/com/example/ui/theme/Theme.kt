package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AuraLightColorScheme = lightColorScheme(
    primary = AuraSapphire,
    onPrimary = PureWhite,
    primaryContainer = AuraPeriwinkleContainer,
    onPrimaryContainer = HardDebtBlue,
    secondary = AuraOrchid,
    onSecondary = PureWhite,
    secondaryContainer = SoftDebtContainer,
    onSecondaryContainer = SoftDebtViolet,
    tertiary = SurplusEmerald,
    onTertiary = PureWhite,
    tertiaryContainer = SurplusEmeraldContainer,
    onTertiaryContainer = SurplusEmerald,
    background = PorcelainCanvas,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SubtleSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = CrispDivider,
    outlineVariant = CrispDivider,
    error = DeficitCoral,
    onError = PureWhite,
    errorContainer = DeficitCoralContainer,
    onErrorContainer = DeficitCoral
)

private val AuraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AuraLedgerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuraLightColorScheme,
        typography = AppTypography,
        shapes = AuraShapes,
        content = content
    )
}
