package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class MajlisAccentPreset(
    val key: String,
    val label: String,
    val primary: Color,
    val container: Color,
    val onPrimary: Color,
    val lightPrimary: Color,
    val lightContainer: Color
) {
    SLATE_BLUE("blue", "أزرق", Color(0xFF0084FF), Color(0xFF0B2542), Color.White, Color(0xFF0084FF), Color(0xFFE3F2FF)),
    PINE("pine", "صنوبري", Color(0xFF2F9E84), Color(0xFF142E28), Color(0xFF061511), Color(0xFF1D7E67), Color(0xFFD6F2EB)),
    AMBER("amber", "عنبري", Color(0xFFD9954E), Color(0xFF2E2215), Color(0xFF1A1107), Color(0xFFB36A1F), Color(0xFFFBE9D4)),
    ROSE("rose", "عنّابي", Color(0xFFD96C83), Color(0xFF311920), Color(0xFF1A090E), Color(0xFFB43F5A), Color(0xFFFCE2E8));

    companion object {
        fun fromKey(key: String?): MajlisAccentPreset =
            entries.firstOrNull { it.key == key } ?: SLATE_BLUE
    }
}

val LocalMajlisAccent = staticCompositionLocalOf { MajlisAccentPreset.SLATE_BLUE }
val LocalMajlisDarkTheme = staticCompositionLocalOf { true }

val MajlisShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MajlisTheme(
    darkTheme: Boolean = true,
    accentPreset: MajlisAccentPreset = MajlisAccentPreset.SLATE_BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentPreset.primary,
            onPrimary = accentPreset.onPrimary,
            primaryContainer = accentPreset.container,
            onPrimaryContainer = accentPreset.primary,
            secondary = SandGoldSecondary,
            onSecondary = OnSandGold,
            secondaryContainer = SandGoldContainer,
            onSecondaryContainer = SandGoldSecondary,
            tertiary = SkyTertiary,
            tertiaryContainer = SkyContainer,
            error = CoralDestructive,
            errorContainer = CoralContainer,
            onError = Color.White,
            onErrorContainer = CoralDestructive,
            background = ObsidianBg,
            onBackground = TextPrimary,
            surface = MajlisSurface,
            onSurface = TextPrimary,
            surfaceVariant = MajlisSurfaceHigh,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = AbyssalBlack,
            surfaceContainerLow = ObsidianBg,
            surfaceContainer = MajlisSurface,
            surfaceContainerHigh = MajlisSurfaceHigh,
            surfaceContainerHighest = MajlisSurfaceHighest,
            outline = MajlisOutline,
            outlineVariant = MajlisOutlineSubtle
        )
    } else {
        lightColorScheme(
            primary = accentPreset.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = accentPreset.lightContainer,
            onPrimaryContainer = accentPreset.lightPrimary,
            secondary = Color(0xFFB36A1F),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFBE9D4),
            onSecondaryContainer = Color(0xFF7D4811),
            tertiary = Color(0xFF287D90),
            tertiaryContainer = Color(0xFFD9EEF2),
            error = Color(0xFFC93C3C),
            errorContainer = Color(0xFFFBE2E2),
            onError = Color.White,
            onErrorContainer = Color(0xFF8C1D1D),
            background = Color(0xFFF5F7FA),
            onBackground = Color(0xFF111827),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111827),
            surfaceVariant = Color(0xFFECEFF4),
            onSurfaceVariant = Color(0xFF525B6A),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF5F7FA),
            surfaceContainer = Color(0xFFFFFFFF),
            surfaceContainerHigh = Color(0xFFECEFF4),
            surfaceContainerHighest = Color(0xFFE1E5EC),
            outline = Color(0xFFD0D6E0),
            outlineVariant = Color(0xFFE5E8EF)
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalMajlisAccent provides accentPreset,
        LocalMajlisDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MajlisTypography,
            shapes = MajlisShapes,
            content = content
        )
    }
}
