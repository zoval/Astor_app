package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AstorExtendedColors(
    val owedByMe: Color = TerracottaRose,
    val owedByMeContainer: Color = TerracottaContainer,
    val owedToMe: Color = MintJade,
    val owedToMeContainer: Color = MintJadeContainer,
    val goldAccent: Color = AntiqueGold,
    val goldBright: Color = BurnishedGold,
    val goldHairline: Color = Color(0x4DC8A862),
    val heroTop: Color = Color(0xFF122B23),
    val heroBottom: Color = Color(0xFF071410),
    val warningAmber: Color = AmberWarning,
)

private val DefaultAstorExtendedColors = AstorExtendedColors()

val LocalAstorColors = staticCompositionLocalOf { DefaultAstorExtendedColors }

private val AstorDarkColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = DeepGoldInk,
    primaryContainer = GoldContainer,
    onPrimaryContainer = BurnishedGold,
    secondary = BurnishedSage,
    onSecondary = ObsidianEmerald,
    secondaryContainer = VelvetMoss,
    onSecondaryContainer = ParchmentIvory,
    tertiary = MintJade,
    onTertiary = ObsidianEmerald,
    tertiaryContainer = MintJadeContainer,
    onTertiaryContainer = MintJade,
    background = ObsidianEmerald,
    onBackground = ParchmentIvory,
    surface = ObsidianEmerald,
    onSurface = ParchmentIvory,
    surfaceVariant = BankersEmerald,
    onSurfaceVariant = MutedLinen,
    surfaceContainerLowest = ObsidianEmerald,
    surfaceContainerLow = DeepPine,
    surfaceContainer = BankersEmerald,
    surfaceContainerHigh = VelvetMoss,
    surfaceContainerHighest = EmeraldHighlight,
    outline = PatinaBrass,
    outlineVariant = Color(0xFF1A3028),
    error = TerracottaRose,
    onError = DeepGoldInk,
    errorContainer = TerracottaContainer,
    onErrorContainer = TerracottaRose,
)

private val AstorShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AstorTheme(
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    CompositionLocalProvider(
        LocalAstorColors provides DefaultAstorExtendedColors,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = AstorDarkColorScheme,
            typography = AstorTypography,
            shapes = AstorShapes,
            content = content,
        )
    }
}

object AstorThemeTokens {
    val extended: AstorExtendedColors
        @Composable get() = LocalAstorColors.current
}
