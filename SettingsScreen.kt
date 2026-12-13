package com.example.twelvewatchtracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    selectedPreset: ColorSchemePreset,
    customConfig: CustomPaletteConfig,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onSelectPreset: (ColorSchemePreset) -> Unit,
    onUpdateCustomConfig: (CustomPaletteConfig) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    var guideExpanded by remember { mutableStateOf(true) }

    fun presetTitle(preset: ColorSchemePreset): String = when (preset) {
        ColorSchemePreset.AMBER -> strings.presetAmberTitle
        ColorSchemePreset.COBALT -> strings.presetCobaltTitle
        ColorSchemePreset.EMERALD -> strings.presetEmeraldTitle
        ColorSchemePreset.COPPER -> strings.presetCopperTitle
        ColorSchemePreset.CUSTOM -> strings.presetCustomTitle
    }

    fun presetSubtitle(preset: ColorSchemePreset): String = when (preset) {
        ColorSchemePreset.AMBER -> strings.presetAmberSubtitle
        ColorSchemePreset.COBALT -> strings.presetCobaltSubtitle
        ColorSchemePreset.EMERALD -> strings.presetEmeraldSubtitle
        ColorSchemePreset.COPPER -> strings.presetCopperSubtitle
        ColorSchemePreset.CUSTOM -> strings.presetCustomSubtitle
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backDesc,
                            tint = palette.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.languageSectionTitle,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.languageSectionSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val isSelected = lang == selectedLanguage
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectLanguage(lang) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) palette.surfaceVariant else palette.background,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.accent else palette.border
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = lang.nativeLabel,
                                                color = palette.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = strings.selectedDesc,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = lang.subtitle,
                                            color = palette.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { guideExpanded = !guideExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.guideTitle,
                                    color = palette.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.guideSubtitle,
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = if (guideExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (guideExpanded) strings.collapseDesc else strings.expandDesc,
                                tint = palette.accent
                            )
                        }

                        if (guideExpanded) {
                            HorizontalDivider(color = palette.border, thickness = 1.dp)

                            GuideSectionBlock(
                                step = strings.guideStep1Title,
                                body = strings.guideStep1Body
                            )
                            GuideSectionBlock(
                                step = strings.guideStep2Title,
                                body = strings.guideStep2Body
                            )
                            GuideSectionBlock(
                                step = strings.guideStep3Title,
                                body = strings.guideStep3Body
                            )
                            GuideSectionBlock(
                                step = strings.guideStep4Title,
                                body = strings.guideStep4Body
                            )
                        }
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.darkThemeTitle,
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isDarkTheme) strings.darkThemeActive else strings.lightThemeActive,
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Switch(checked = isDarkTheme, onCheckedChange = { onToggleDarkTheme() })
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.colorSchemeTitle,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.colorSchemeSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )

                        ColorSchemePreset.entries.forEach { preset ->
                            val isSelected = preset == selectedPreset
                            val swatchColor = when {
                                preset == ColorSchemePreset.CUSTOM && isDarkTheme -> Color(customConfig.darkAccent)
                                preset == ColorSchemePreset.CUSTOM && !isDarkTheme -> Color(customConfig.lightAccent)
                                isDarkTheme -> preset.darkAccent
                                else -> preset.lightAccent
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPreset(preset) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) palette.surfaceVariant else palette.background,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) palette.accent else palette.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, palette.border, CircleShape)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = presetTitle(preset),
                                                color = palette.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = presetSubtitle(preset),
                                                color = palette.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = strings.selectedDesc,
                                            tint = palette.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedPreset == ColorSchemePreset.CUSTOM) {
                item {
                    ManualPaletteEditorCard(
                        isDarkTheme = isDarkTheme,
                        config = customConfig,
                        onUpdateConfig = onUpdateCustomConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideSectionBlock(
    step: String,
    body: String
) {
    val palette = LocalWatchPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = step,
            color = palette.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = body,
            color = palette.textPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun ManualPaletteEditorCard(
    isDarkTheme: Boolean,
    config: CustomPaletteConfig,
    onUpdateConfig: (CustomPaletteConfig) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current

    val accentSwatches = listOf(
        0xFFE5A93BL, 0xFFB87914L, 0xFF4EA8DEL, 0xFF1D6FA5L,
        0xFF2EC486L, 0xFF167C52L, 0xFFE07A5FL, 0xFFB85038L,
        0xFFC084FCL, 0xFFF472B6L, 0xFF38BDF8L, 0xFFFACC15L
    )
    val darkBgSwatches = listOf(
        0xFF0E1014L, 0xFF111318L, 0xFF0B1320L, 0xFF141218L, 0xFF0F1714L
    )
    val darkSurfaceSwatches = listOf(
        0xFF161920L, 0xFF1A1E27L, 0xFF162235L, 0xFF1E1A24L, 0xFF17241FL
    )
    val lightBgSwatches = listOf(
        0xFFF6F7F9L, 0xFFFFFFFFL, 0xFFF2F5F9L, 0xFFFAF6F0L, 0xFFF2F7F4L
    )
    val lightSurfaceSwatches = listOf(
        0xFFFFFFFFL, 0xFFF8F9FBL, 0xFFEFF3F8L, 0xFFFDFBF7L, 0xFFEFF6F2L
    )

    val currentAccent = if (isDarkTheme) config.darkAccent else config.lightAccent
    val currentBg = if (isDarkTheme) config.darkBackground else config.lightBackground
    val currentSurface = if (isDarkTheme) config.darkSurface else config.lightSurface

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDarkTheme) strings.manualDarkTitle else strings.manualLightTitle,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.manualSubtitle,
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = { onUpdateConfig(CustomPaletteConfig()) }) {
                    Text(strings.resetAction, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            ColorChannelControl(
                label = strings.channelAccent,
                colorLong = currentAccent,
                swatches = accentSwatches,
                onColorChange = { newColor ->
                    onUpdateConfig(
                        if (isDarkTheme) config.copy(darkAccent = newColor)
                        else config.copy(lightAccent = newColor)
                    )
                }
            )

            HorizontalDivider(color = palette.border, thickness = 1.dp)

            ColorChannelControl(
                label = strings.channelBackground,
                colorLong = currentBg,
                swatches = if (isDarkTheme) darkBgSwatches else lightBgSwatches,
                onColorChange = { newColor ->
                    onUpdateConfig(
                        if (isDarkTheme) config.copy(darkBackground = newColor)
                        else config.copy(lightBackground = newColor)
                    )
                }
            )

            HorizontalDivider(color = palette.border, thickness = 1.dp)

            ColorChannelControl(
                label = strings.channelSurface,
                colorLong = currentSurface,
                swatches = if (isDarkTheme) darkSurfaceSwatches else lightSurfaceSwatches,
                onColorChange = { newColor ->
                    onUpdateConfig(
                        if (isDarkTheme) config.copy(darkSurface = newColor)
                        else config.copy(lightSurface = newColor)
                    )
                }
            )

            HorizontalDivider(color = palette.border, thickness = 1.dp)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactStatusColorField(
                    label = strings.statusPositive,
                    colorLong = config.positive,
                    onColorChange = { onUpdateConfig(config.copy(positive = it)) },
                    modifier = Modifier.weight(1f)
                )
                CompactStatusColorField(
                    label = strings.statusWarning,
                    colorLong = config.warning,
                    onColorChange = { onUpdateConfig(config.copy(warning = it)) },
                    modifier = Modifier.weight(1f)
                )
                CompactStatusColorField(
                    label = strings.statusDanger,
                    colorLong = config.danger,
                    onColorChange = { onUpdateConfig(config.copy(danger = it)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ColorChannelControl(
    label: String,
    colorLong: Long,
    swatches: List<Long>,
    onColorChange: (Long) -> Unit
) {
    val palette = LocalWatchPalette.current
    var hexInput by remember(colorLong) { mutableStateOf(formatHexColor(colorLong)) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(colorLong))
                        .border(1.dp, palette.border, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(label, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw.take(7)
                    hexInput = filtered
                    parseHexColor(filtered)?.let { onColorChange(it) }
                },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = palette.textPrimary
                ),
                modifier = Modifier.width(116.dp)
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(swatches) { swatch ->
                val selected = (swatch and 0xFFFFFFL) == (colorLong and 0xFFFFFFL)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) palette.textPrimary else palette.border,
                            shape = CircleShape
                        )
                        .clickable { onColorChange(swatch) }
                )
            }
        }
    }
}

@Composable
private fun CompactStatusColorField(
    label: String,
    colorLong: Long,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWatchPalette.current
    var hexInput by remember(colorLong) { mutableStateOf(formatHexColor(colorLong)) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(colorLong))
                    .border(1.dp, palette.border, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(label, color = palette.textSecondary, fontSize = 11.sp)
        }
        OutlinedTextField(
            value = hexInput,
            onValueChange = { raw ->
                val filtered = raw.take(7)
                hexInput = filtered
                parseHexColor(filtered)?.let { onColorChange(it) }
            },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = palette.textPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
