package com.example.twelvewatchtracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

enum class ColorSchemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val darkAccent: Color,
    val lightAccent: Color
) {
    AMBER(
        id = "AMBER",
        title = "Янтарный хронограф",
        subtitle = "Тёплое золото и песочный акцент",
        darkAccent = Color(0xFFE5A93B),
        lightAccent = Color(0xFFB87914)
    ),
    COBALT(
        id = "COBALT",
        title = "Морской кобальт",
        subtitle = "Холодный стальной и глубокий синий",
        darkAccent = Color(0xFF4EA8DE),
        lightAccent = Color(0xFF1D6FA5)
    ),
    EMERALD(
        id = "EMERALD",
        title = "Изумрудный калибр",
        subtitle = "Спокойный зелёный циферблат",
        darkAccent = Color(0xFF2EC486),
        lightAccent = Color(0xFF167C52)
    ),
    COPPER(
        id = "COPPER",
        title = "Медный циферблат",
        subtitle = "Насыщенный медно-терракотовый тон",
        darkAccent = Color(0xFFE07A5F),
        lightAccent = Color(0xFFB85038)
    ),
    CUSTOM(
        id = "CUSTOM",
        title = "Своя гамма",
        subtitle = "Ручная настройка цветов и HEX",
        darkAccent = Color(0xFFE5A93B),
        lightAccent = Color(0xFFB87914)
    );

    companion object {
        fun fromId(id: String?): ColorSchemePreset =
            entries.firstOrNull { it.id == id } ?: AMBER
    }
}

data class CustomPaletteConfig(
    val darkBackground: Long = 0xFF0E1014L,
    val darkSurface: Long = 0xFF161920L,
    val darkAccent: Long = 0xFFE5A93BL,
    val lightBackground: Long = 0xFFF6F7F9L,
    val lightSurface: Long = 0xFFFFFFFFL,
    val lightAccent: Long = 0xFFB87914L,
    val positive: Long = 0xFF34C759L,
    val warning: Long = 0xFFE5A93BL,
    val danger: Long = 0xFFFF5252L
)

@Immutable
data class WatchPalette(
    val isDark: Boolean,
    val preset: ColorSchemePreset,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    val coscBand: Color,
    val zeroLine: Color
)

private fun contrastingTextFor(color: Color): Color =
    if (color.luminance() > 0.42f) Color(0xFF101317) else Color(0xFFF4F6FA)

private fun secondaryTextFor(primary: Color): Color =
    if (primary.luminance() > 0.42f) Color(0xFF9AA3B2) else Color(0xFF5C6575)

private fun borderFor(surface: Color, isDark: Boolean): Color =
    if (isDark) Color(0xFF2A2F3B) else Color(0xFFDDE2EA)

private fun surfaceVariantFor(surface: Color, isDark: Boolean): Color =
    if (isDark) Color(0xFF1E222B) else Color(0xFFECEFF4)

private fun buildPalette(
    isDark: Boolean,
    preset: ColorSchemePreset,
    customConfig: CustomPaletteConfig
): WatchPalette {
    val bg: Color
    val surf: Color
    val acc: Color
    val pos: Color
    val warn: Color
    val dng: Color

    if (preset == ColorSchemePreset.CUSTOM) {
        if (isDark) {
            bg = Color(customConfig.darkBackground)
            surf = Color(customConfig.darkSurface)
            acc = Color(customConfig.darkAccent)
        } else {
            bg = Color(customConfig.lightBackground)
            surf = Color(customConfig.lightSurface)
            acc = Color(customConfig.lightAccent)
        }
        pos = Color(customConfig.positive)
        warn = Color(customConfig.warning)
        dng = Color(customConfig.danger)
    } else {
        if (isDark) {
            bg = Color(0xFF0E1014)
            surf = Color(0xFF161920)
            acc = preset.darkAccent
        } else {
            bg = Color(0xFFF6F7F9)
            surf = Color(0xFFFFFFFF)
            acc = preset.lightAccent
        }
        pos = if (isDark) Color(0xFF34C759) else Color(0xFF1E8E3E)
        warn = if (isDark) Color(0xFFE5A93B) else Color(0xFFB87914)
        dng = if (isDark) Color(0xFFFF5252) else Color(0xFFD93025)
    }

    val textPrimary = contrastingTextFor(bg)
    val textSecondary = secondaryTextFor(textPrimary)
    val onAccent = contrastingTextFor(acc)

    return WatchPalette(
        isDark = isDark,
        preset = preset,
        background = bg,
        surface = surf,
        surfaceVariant = surfaceVariantFor(surf, isDark),
        border = borderFor(surf, isDark),
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accent = acc,
        onAccent = onAccent,
        positive = pos,
        warning = warn,
        danger = dng,
        coscBand = pos.copy(alpha = 0.16f),
        zeroLine = if (isDark) Color(0xFF454D5E) else Color(0xFFB8C0CE)
    )
}

val DarkWatchPalette = buildPalette(true, ColorSchemePreset.AMBER, CustomPaletteConfig())
val LightWatchPalette = buildPalette(false, ColorSchemePreset.AMBER, CustomPaletteConfig())

val LocalWatchPalette = staticCompositionLocalOf { DarkWatchPalette }

@Composable
fun TwelveWatchTheme(
    darkTheme: Boolean,
    colorSchemePreset: ColorSchemePreset = ColorSchemePreset.AMBER,
    customConfig: CustomPaletteConfig = CustomPaletteConfig(),
    content: @Composable () -> Unit
) {
    val palette = buildPalette(
        isDark = darkTheme,
        preset = colorSchemePreset,
        customConfig = customConfig
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalWatchPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalWatchPalette.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ),
        border = BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

fun formatHexColor(colorLong: Long): String =
    String.format("#%06X", (colorLong and 0xFFFFFFL).toInt())

fun parseHexColor(input: String): Long? {
    val cleaned = input.trim().removePrefix("#")
    if (cleaned.length != 6) return null
    val rgb = cleaned.toLongOrNull(16) ?: return null
    return 0xFF000000L or rgb
}
