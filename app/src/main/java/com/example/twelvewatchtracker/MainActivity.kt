package com.example.twelvewatchtracker

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private enum class AppTab(val icon: ImageVector) {
    MEASURE(Icons.Default.Watch),
    ANALYTICS(Icons.Default.Analytics),
    HISTORY(Icons.Default.History)
}

private fun AppTab.label(strings: AppStrings): String = when (this) {
    AppTab.MEASURE -> strings.tabMeasure
    AppTab.ANALYTICS -> strings.tabAnalytics
    AppTab.HISTORY -> strings.tabHistory
}

private fun loadCustomPaletteConfig(prefs: android.content.SharedPreferences): CustomPaletteConfig {
    val def = CustomPaletteConfig()
    return CustomPaletteConfig(
        darkBackground = prefs.getLong("custom_dark_bg", def.darkBackground),
        darkSurface = prefs.getLong("custom_dark_surface", def.darkSurface),
        darkAccent = prefs.getLong("custom_dark_accent", def.darkAccent),
        lightBackground = prefs.getLong("custom_light_bg", def.lightBackground),
        lightSurface = prefs.getLong("custom_light_surface", def.lightSurface),
        lightAccent = prefs.getLong("custom_light_accent", def.lightAccent),
        positive = prefs.getLong("custom_positive", def.positive),
        warning = prefs.getLong("custom_warning", def.warning),
        danger = prefs.getLong("custom_danger", def.danger)
    )
}

private fun saveCustomPaletteConfig(prefs: android.content.SharedPreferences, cfg: CustomPaletteConfig) {
    prefs.edit()
        .putLong("custom_dark_bg", cfg.darkBackground)
        .putLong("custom_dark_surface", cfg.darkSurface)
        .putLong("custom_dark_accent", cfg.darkAccent)
        .putLong("custom_light_bg", cfg.lightBackground)
        .putLong("custom_light_surface", cfg.lightSurface)
        .putLong("custom_light_accent", cfg.lightAccent)
        .putLong("custom_positive", cfg.positive)
        .putLong("custom_warning", cfg.warning)
        .putLong("custom_danger", cfg.danger)
        .apply()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("twelve_ui_prefs", Context.MODE_PRIVATE)
        setContent {
            var language by remember {
                mutableStateOf(AppLanguage.fromCode(prefs.getString("app_language", null)))
            }
            var isDarkTheme by remember { mutableStateOf(prefs.getBoolean("dark_theme", true)) }
            var colorPreset by remember {
                mutableStateOf(ColorSchemePreset.fromId(prefs.getString("color_scheme_preset", null)))
            }
            var customConfig by remember { mutableStateOf(loadCustomPaletteConfig(prefs)) }
            val scope = rememberCoroutineScope()
            val appContext = this@MainActivity

            ProvideAppStrings(language = language) {
                TwelveWatchTheme(
                    darkTheme = isDarkTheme,
                    colorSchemePreset = colorPreset,
                    customConfig = customConfig
                ) {
                    val palette = LocalWatchPalette.current
                    Surface(modifier = Modifier.fillMaxSize(), color = palette.background) {
                        WatchTrackerApp(
                            selectedLanguage = language,
                            isDarkTheme = isDarkTheme,
                            selectedPreset = colorPreset,
                            customConfig = customConfig,
                            onSelectLanguage = { newLang ->
                                language = newLang
                                prefs.edit().putString("app_language", newLang.code).apply()
                                scope.launch { refreshWatchTrackerWidget(appContext) }
                            },
                            onToggleTheme = {
                                isDarkTheme = !isDarkTheme
                                prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
                            },
                            onSelectPreset = { newPreset ->
                                colorPreset = newPreset
                                prefs.edit().putString("color_scheme_preset", newPreset.id).apply()
                            },
                            onUpdateCustomConfig = { updated ->
                                customConfig = updated
                                saveCustomPaletteConfig(prefs, updated)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WatchTrackerApp(
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    selectedPreset: ColorSchemePreset,
    customConfig: CustomPaletteConfig,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectPreset: (ColorSchemePreset) -> Unit,
    onUpdateCustomConfig: (CustomPaletteConfig) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val dao = remember { WatchDatabase.getInstance(context).watchDao() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSettings by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(AppTab.MEASURE) }
    var currentReferenceMillis by remember { mutableLongStateOf(NtpTimeProvider.nowMillis()) }
    val watches by dao.observeWatches().collectAsState(initial = emptyList())
    var selectedWatchId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        launch { NtpTimeProvider.syncWithNtp() }
        while (true) {
            currentReferenceMillis = NtpTimeProvider.nowMillis()
            delay(50)
        }
    }

    LaunchedEffect(watches.size) {
        if (watches.isEmpty()) {
            val firstWatch = WatchEntity(name = strings.defaultWatch1Name, caliber = strings.defaultWatch1Caliber)
            dao.insertWatch(firstWatch)
            dao.insertWatch(WatchEntity(name = strings.defaultWatch2Name, caliber = strings.defaultWatch2Caliber))
            selectedWatchId = firstWatch.id
        } else if (selectedWatchId == null || watches.none { it.id == selectedWatchId }) {
            selectedWatchId = watches.first().id
        }
    }

    val filteredWatches = remember(watches, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) watches
        else watches.filter { it.name.lowercase().contains(q) || it.caliber.lowercase().contains(q) }
    }

    val activeWatch = watches.find { it.id == selectedWatchId } ?: watches.firstOrNull()

    LaunchedEffect(activeWatch?.id) {
        if (activeWatch != null) {
            refreshWatchTrackerWidget(context, activeWatch.id)
        }
    }

    val watchCheckpoints by remember(activeWatch?.id) {
        if (activeWatch != null) dao.observeCheckpointsForWatch(activeWatch.id)
        else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var selectedPositionFilter by remember { mutableStateOf(FILTER_ALL_POSITIONS) }
    val availablePositions = remember(watchCheckpoints) { watchCheckpoints.map { it.positionTag }.distinct() }

    LaunchedEffect(activeWatch?.id, availablePositions) {
        if (selectedPositionFilter != FILTER_ALL_POSITIONS && selectedPositionFilter !in availablePositions) {
            selectedPositionFilter = FILTER_ALL_POSITIONS
        }
    }

    val filteredCheckpoints = remember(watchCheckpoints, selectedPositionFilter) {
        if (selectedPositionFilter == FILTER_ALL_POSITIONS) watchCheckpoints
        else watchCheckpoints.filter { it.positionTag == selectedPositionFilter }
    }

    val stats = remember(filteredCheckpoints) { calculateWatchStats(filteredCheckpoints) }
    val positionSummaries = remember(watchCheckpoints) { calculatePositionSummaries(watchCheckpoints) }

    var pendingCapture by remember { mutableStateOf<PendingCapture?>(null) }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var showPhotoCapture by remember { mutableStateOf(false) }
    var showAddWatchDialog by remember { mutableStateOf(false) }
    var showWatchDetail by remember { mutableStateOf(false) }
    var watchToDelete by remember { mutableStateOf<WatchEntity?>(null) }
    var selectedCheckpoint by remember { mutableStateOf<CheckpointEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetWatchId = activeWatch?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                HistoryImporter.importFromUri(context, uri, targetWatchId, dao)
                    .onSuccess { res ->
                        refreshWatchTrackerWidget(context, targetWatchId)
                        snackbarHostState.showSnackbar(strings.importSuccess(res.importedCount))
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(strings.importError(err.message ?: "—"))
                    }
            }
        }
    }

    if (showSettings) {
        SettingsScreen(
            selectedLanguage = selectedLanguage,
            isDarkTheme = isDarkTheme,
            selectedPreset = selectedPreset,
            customConfig = customConfig,
            onSelectLanguage = onSelectLanguage,
            onToggleDarkTheme = onToggleTheme,
            onSelectPreset = onSelectPreset,
            onUpdateCustomConfig = onUpdateCustomConfig,
            onBack = { showSettings = false }
        )
        return
    }

    if (showPhotoCapture) {
        PhotoCaptureScreen(
            nowMillis = currentReferenceMillis,
            onClose = { showPhotoCapture = false },
            onPhotoCaptured = { capturedMillis, path ->
                showPhotoCapture = false
                capturedPhotoPath = path
                pendingCapture = PendingCapture(referenceMillis = capturedMillis, markerHour = 12, secondsValue = 0)
            }
        )
        return
    }

    if (activeWatch != null && showWatchDetail) {
        WatchDetailScreen(
            watch = activeWatch,
            checkpoints = watchCheckpoints,
            stats = stats,
            nowMillis = currentReferenceMillis,
            onBack = { showWatchDetail = false },
            onSaveWatch = { updated ->
                scope.launch {
                    dao.updateWatch(updated)
                    if (updated.reminderEnabled) {
                        WatchReminderScheduler.scheduleReminder(
                            context = context,
                            watchId = updated.id,
                            watchName = updated.name,
                            intervalValue = updated.reminderIntervalValue,
                            unit = updated.reminderUnit
                        )
                    } else {
                        WatchReminderScheduler.cancelReminder(context, updated.id)
                    }
                    refreshWatchTrackerWidget(context, updated.id)
                    showWatchDetail = false
                }
            },
            onRequestDeleteWatch = { watchToDelete = it }
        )
        watchToDelete?.let { target ->
            DeleteWatchConfirmDialog(
                watch = target,
                onDismiss = { watchToDelete = null },
                onConfirmDelete = {
                    scope.launch {
                        WatchReminderScheduler.cancelReminder(context, target.id)
                        dao.deleteWatch(target)
                        if (selectedWatchId == target.id) selectedWatchId = null
                        refreshWatchTrackerWidget(context, null)
                        watchToDelete = null
                        showWatchDetail = false
                    }
                }
            )
        }
        return
    }

    selectedCheckpoint?.let { cp ->
        CheckpointDetailScreen(
            checkpoint = cp,
            onBack = { selectedCheckpoint = null },
            onSave = { updated ->
                scope.launch {
                    dao.updateCheckpoint(updated)
                    refreshWatchTrackerWidget(context, updated.watchId)
                    selectedCheckpoint = null
                }
            },
            onDelete = { target ->
                scope.launch {
                    dao.deleteCheckpoint(target)
                    refreshWatchTrackerWidget(context, target.watchId)
                    selectedCheckpoint = null
                }
            }
        )
        return
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = palette.surface,
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val tabLabel = tab.label(strings)
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tabLabel) },
                        label = { Text(tabLabel, fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.accent,
                            selectedTextColor = palette.accent,
                            indicatorColor = palette.surfaceVariant,
                            unselectedIconColor = palette.textSecondary,
                            unselectedTextColor = palette.textSecondary
                        )
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
        ) {
            item {
                AtomicClockHeader(
                    timeMillis = currentReferenceMillis,
                    isSynced = NtpTimeProvider.isSynced,
                    onSyncClick = { scope.launch { NtpTimeProvider.syncWithNtp() } },
                    onOpenSettingsClick = { showSettings = true }
                )
            }

            item {
                WatchCollectionBar(
                    watches = filteredWatches,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedId = activeWatch?.id.orEmpty(),
                    onSelect = { selectedWatchId = it },
                    onAddWatch = { showAddWatchDialog = true }
                )
            }

            when (currentTab) {
                AppTab.MEASURE -> {
                    item {
                        QuarterMarkersBar(
                            onMarkerClick = { markerHour, secondsValue ->
                                capturedPhotoPath = null
                                pendingCapture = PendingCapture(
                                    referenceMillis = NtpTimeProvider.nowMillis(),
                                    markerHour = markerHour,
                                    secondsValue = secondsValue
                                )
                            },
                            onPhotoClick = { showPhotoCapture = true }
                        )
                    }

                    activeWatch?.let { watch ->
                        item {
                            StatsCard(watch = watch, stats = stats, onOpenDetail = { showWatchDetail = true })
                        }
                    }
                }

                AppTab.ANALYTICS -> {
                    if (stats.historyRates.isNotEmpty()) {
                        item {
                            RateChartCard(rates = stats.historyRates, showCoscBand = activeWatch?.coscTarget ?: true)
                        }
                    } else {
                        item {
                            MinimalCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = strings.chartNoData,
                                    color = palette.textSecondary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    if (positionSummaries.isNotEmpty()) {
                        item {
                            PositionSummaryCard(summaries = positionSummaries)
                        }
                    }
                }

                AppTab.HISTORY -> {
                    if (availablePositions.isNotEmpty()) {
                        item {
                            PositionFilterBar(
                                positions = availablePositions,
                                selectedPosition = selectedPositionFilter,
                                onSelectPosition = { selectedPositionFilter = it }
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val titleSuffix = if (selectedPositionFilter == FILTER_ALL_POSITIONS) "" else " • $selectedPositionFilter"
                            Text(
                                text = strings.historyTitle(filteredCheckpoints.size, titleSuffix),
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (activeWatch != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(strings.importAction, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (filteredCheckpoints.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                HistoryExporter.exportAndShare(context, activeWatch, filteredCheckpoints, ExportFormat.CSV)
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            Text("CSV", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        TextButton(
                                            onClick = {
                                                HistoryExporter.exportAndShare(context, activeWatch, filteredCheckpoints, ExportFormat.JSON)
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            Text("JSON", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredCheckpoints.isEmpty()) {
                        item {
                            Text(
                                text = strings.emptyHistoryHint,
                                color = palette.textSecondary,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        items(filteredCheckpoints.reversed(), key = { it.id }) { cp ->
                            CheckpointRow(
                                cp = cp,
                                onClick = { selectedCheckpoint = cp },
                                onDelete = {
                                    scope.launch {
                                        dao.deleteCheckpoint(cp)
                                        refreshWatchTrackerWidget(context, cp.watchId)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingCapture?.let { capture ->
        val targetWatchId = activeWatch?.id ?: return@let
        CaptureCheckpointDialog(
            capture = capture,
            onDismiss = {
                pendingCapture = null
                capturedPhotoPath = null
            },
            onSave = { watchMillis, positionTag, isReset ->
                scope.launch {
                    dao.insertCheckpoint(
                        CheckpointEntity(
                            watchId = targetWatchId,
                            referenceTimeMillis = capture.referenceMillis,
                            watchDisplayedMillis = watchMillis,
                            positionTag = positionTag,
                            markerHour = capture.markerHour,
                            isReset = isReset,
                            photoPath = capturedPhotoPath
                        )
                    )
                    refreshWatchTrackerWidget(context, targetWatchId)
                    pendingCapture = null
                    capturedPhotoPath = null
                }
            }
        )
    }

    if (showAddWatchDialog) {
        AddWatchDialog(
            onDismiss = { showAddWatchDialog = false },
            onAdd = { name, caliber ->
                scope.launch {
                    val newWatch = WatchEntity(name = name, caliber = caliber)
                    dao.insertWatch(newWatch)
                    selectedWatchId = newWatch.id
                    refreshWatchTrackerWidget(context, newWatch.id)
                    showAddWatchDialog = false
                }
            }
        )
    }
}
