package com.example.twelvewatchtracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchDetailScreen(
    watch: WatchEntity,
    checkpoints: List<CheckpointEntity>,
    stats: CalculatedStats,
    nowMillis: Long,
    onBack: () -> Unit,
    onSaveWatch: (WatchEntity) -> Unit,
    onRequestDeleteWatch: (WatchEntity) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var name by remember(watch.id) { mutableStateOf(watch.name) }
    var caliber by remember(watch.id) { mutableStateOf(watch.caliber) }
    var bphText by remember(watch.id) { mutableStateOf(watch.frequencyBph.toString()) }
    var reserveText by remember(watch.id) { mutableStateOf(watch.powerReserveHours.toString()) }
    var serviceDate by remember(watch.id) { mutableStateOf(watch.lastServiceDate) }
    var coscTarget by remember(watch.id) { mutableStateOf(watch.coscTarget) }
    var notes by remember(watch.id) { mutableStateOf(watch.notes) }
    var reminderEnabled by remember(watch.id) { mutableStateOf(watch.reminderEnabled) }
    var intervalText by remember(watch.id) { mutableStateOf(watch.reminderIntervalValue.toString()) }
    var reminderUnit by remember(watch.id) { mutableStateOf(watch.reminderUnit) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(reminderEnabled) {
        if (reminderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val lastCheckpointMillis = checkpoints.maxByOrNull { it.referenceTimeMillis }?.referenceTimeMillis
    val elapsedHours = lastCheckpointMillis?.let { ((nowMillis - it) / 3_600_000.0).coerceAtLeast(0.0) }
    val reserveHoursTotal = reserveText.toIntOrNull() ?: watch.powerReserveHours
    val remainingReserveHours = elapsedHours?.let { (reserveHoursTotal - it).coerceAtLeast(0.0) }

    val activeRate = stats.dailyRateSpd ?: stats.averageSpd
    val coscStatusText = remember(activeRate, coscTarget, strings) {
        if (!coscTarget) strings.standardModeText
        else if (activeRate == null) strings.coscNoDataText
        else if (activeRate in -4.0..6.0) strings.coscInRangeText
        else strings.coscOutRangeText
    }
    val coscStatusColor = remember(activeRate, coscTarget, palette) {
        if (!coscTarget || activeRate == null) palette.textSecondary
        else if (activeRate in -4.0..6.0) palette.positive else palette.danger
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(strings.watchDetailTitle, color = palette.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backDesc, tint = palette.textPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { onRequestDeleteWatch(watch) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, tint = palette.danger)
                    }
                    IconButton(
                        onClick = {
                            onSaveWatch(
                                watch.copy(
                                    name = name.trim().ifBlank { watch.name },
                                    caliber = caliber.trim().ifBlank { strings.defaultCaliberFallback },
                                    frequencyBph = bphText.toIntOrNull()?.coerceIn(14400, 72000) ?: watch.frequencyBph,
                                    powerReserveHours = reserveText.toIntOrNull()?.coerceIn(1, 500) ?: watch.powerReserveHours,
                                    lastServiceDate = serviceDate.trim().ifBlank { strings.defaultServiceDate },
                                    coscTarget = coscTarget,
                                    notes = notes.trim(),
                                    reminderEnabled = reminderEnabled,
                                    reminderIntervalValue = intervalText.toIntOrNull()?.coerceIn(1, 365) ?: watch.reminderIntervalValue,
                                    reminderUnit = reminderUnit
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.Check, contentDescription = strings.saveAction, tint = palette.accent)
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.accuracyStatusLabel, color = palette.textSecondary, fontSize = 12.sp)
                        Text(coscStatusText, color = coscStatusColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        remainingReserveHours?.let { rem ->
                            Text(
                                text = strings.powerReserveEstimate(rem, reserveHoursTotal, elapsedHours ?: 0.0),
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(strings.modelFieldLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = caliber,
                            onValueChange = { caliber = it },
                            label = { Text(strings.caliberFieldLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = bphText,
                                onValueChange = { bphText = it.filter(Char::isDigit) },
                                label = { Text(strings.bphFieldLabel) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = reserveText,
                                onValueChange = { reserveText = it.filter(Char::isDigit) },
                                label = { Text(strings.reserveFieldLabel) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = serviceDate,
                            onValueChange = { serviceDate = it },
                            label = { Text(strings.lastServiceFieldLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.coscSwitchLabel, color = palette.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = coscTarget, onCheckedChange = { coscTarget = it })
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(strings.notesFieldLabel) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.reminderSwitchLabel, color = palette.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                        }
                        if (reminderEnabled) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = intervalText,
                                    onValueChange = { intervalText = it.filter(Char::isDigit) },
                                    label = { Text(strings.intervalFieldLabel) },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = reminderUnit == "HOURS",
                                    onClick = { reminderUnit = "HOURS" },
                                    label = { Text(strings.unitHours) }
                                )
                                FilterChip(
                                    selected = reminderUnit == "DAYS",
                                    onClick = { reminderUnit = "DAYS" },
                                    label = { Text(strings.unitDays) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
