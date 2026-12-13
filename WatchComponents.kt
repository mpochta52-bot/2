package com.example.twelvewatchtracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

const val FILTER_ALL_POSITIONS = "__ALL_POSITIONS__"

data class PositionSummaryItem(
    val positionTag: String,
    val checkpointsCount: Int,
    val avgOffsetSec: Double,
    val avgSpd: Double?
)

@Composable
fun positionTagsList(): List<String> {
    val s = LocalAppStrings.current
    return listOf(s.posOnWrist, s.posDialUp, s.posCrownDown, s.posInBox)
}

fun calculatePositionSummaries(checkpoints: List<CheckpointEntity>): List<PositionSummaryItem> {
    if (checkpoints.isEmpty()) return emptyList()

    return checkpoints
        .groupBy { it.positionTag.ifBlank { "—" } }
        .map { (tag, items) ->
            val sorted = items.sortedBy { it.referenceTimeMillis }
            val avgOffset = sorted.map { it.offsetSeconds }.average()

            val rates = mutableListOf<Double>()
            for (i in 1 until sorted.size) {
                val prev = sorted[i - 1]
                val curr = sorted[i]
                if (curr.isReset) continue
                val elapsedDays = (curr.referenceTimeMillis - prev.referenceTimeMillis) / 86_400_000.0
                if (elapsedDays > 0.0001) {
                    rates += (curr.offsetSeconds - prev.offsetSeconds) / elapsedDays
                }
            }

            PositionSummaryItem(
                positionTag = tag,
                checkpointsCount = sorted.size,
                avgOffsetSec = avgOffset,
                avgSpd = if (rates.isNotEmpty()) rates.average() else null
            )
        }
        .sortedByDescending { it.checkpointsCount }
}

@Composable
fun AtomicClockHeader(
    timeMillis: Long,
    isSynced: Boolean,
    onSyncClick: () -> Unit,
    onOpenSettingsClick: () -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val formatter = remember { SimpleDateFormat("HH:mm:ss.S", Locale.getDefault()) }
    val dateStr = remember(timeMillis / 100) { formatter.format(Date(timeMillis)) }

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isSynced) palette.positive else palette.warning)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSynced) strings.ntpAtomic else strings.localTime,
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateStr,
                    color = palette.textPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Row {
                IconButton(onClick = onSyncClick) {
                    Icon(Icons.Default.Refresh, contentDescription = strings.syncNtpDesc, tint = palette.accent)
                }
                IconButton(onClick = onOpenSettingsClick) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = strings.settingsDesc,
                        tint = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun WatchCollectionBar(
    watches: List<WatchEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedId: String,
    onSelect: (String) -> Unit,
    onAddWatch: () -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = { Text(strings.searchPlaceholder, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.searchDesc, tint = palette.textSecondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = strings.clearDesc, tint = palette.textSecondary)
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(watches, key = { it.id }) { watch ->
                val selected = watch.id == selectedId
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(watch.id) },
                    label = { Text(watch.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    )
                )
            }
            item {
                AssistChip(
                    onClick = onAddWatch,
                    label = { Text(strings.addWatchChip) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
fun QuarterMarkersBar(
    onMarkerClick: (markerHour: Int, secondsValue: Int) -> Unit,
    onPhotoClick: () -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val markers = listOf(
        Triple(3, 15, strings.marker3Label),
        Triple(6, 30, strings.marker6Label),
        Triple(9, 45, strings.marker9Label),
        Triple(12, 0, strings.marker12Label)
    )

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.quarterTitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                markers.forEach { (hour, sec, label) ->
                    Button(
                        onClick = { onMarkerClick(hour, sec) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        )
                    ) {
                        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            OutlinedButton(
                onClick = onPhotoClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = palette.accent)
                Spacer(Modifier.width(8.dp))
                Text(strings.photoCaptureButton, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun StatsCard(watch: WatchEntity, stats: CalculatedStats, onOpenDetail: () -> Unit) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(watch.name, color = palette.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("${watch.caliber} • ${watch.frequencyBph} bph", color = palette.textSecondary, fontSize = 13.sp)
                }
                TextButton(onClick = onOpenDetail) {
                    Text(strings.cardButton, color = palette.accent, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricBox(
                    title = strings.currentRateLabel,
                    value = stats.dailyRateSpd?.let { formatSigned(it, "s/d") } ?: "—",
                    highlight = true
                )
                MetricBox(
                    title = strings.averageRateLabel,
                    value = stats.averageSpd?.let { formatSigned(it, "s/d") } ?: "—"
                )
                MetricBox(
                    title = strings.offsetLabel,
                    value = stats.currentOffsetSec?.let { formatSigned(it, "s") } ?: "—"
                )
            }
        }
    }
}

@Composable
fun MetricBox(title: String, value: String, highlight: Boolean = false) {
    val palette = LocalWatchPalette.current
    Column {
        Text(title, color = palette.textSecondary, fontSize = 12.sp)
        Text(
            text = value,
            color = if (highlight) palette.accent else palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun RateChartCard(rates: List<Double>, showCoscBand: Boolean = true) {
    if (rates.isEmpty()) return
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current

    var selectedIndex by remember(rates) { mutableStateOf<Int?>(rates.lastIndex) }
    val maxAbsRate = remember(rates) { (rates.maxOfOrNull { abs(it) } ?: 8.0).coerceAtLeast(8.0).toFloat() }
    val scaleLimit = remember(maxAbsRate) { (maxAbsRate * 1.2f).coerceAtLeast(8f) }

    fun valueToY(rate: Double, height: Float): Float {
        val midY = height / 2f
        val halfSpan = height * 0.42f
        val normalized = (rate.toFloat() / scaleLimit).coerceIn(-1f, 1f)
        return midY - normalized * halfSpan
    }

    fun indexToX(index: Int, width: Float): Float {
        if (rates.size <= 1) return width / 2f
        val padX = width * 0.08f
        val usableW = (width - padX * 2f).coerceAtLeast(1f)
        return padX + (index.toFloat() / (rates.size - 1)) * usableW
    }

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.chartTitle, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                selectedIndex?.let { idx ->
                    rates.getOrNull(idx)?.let { value ->
                        Text(
                            text = strings.chartIntervalLabel(idx + 1, formatSigned(value, "s/d")),
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(String.format(Locale.US, "+%.0f", scaleLimit), color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("0", color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text(String.format(Locale.US, "-%.0f", scaleLimit), color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .pointerInput(rates) {
                            detectTapGestures { tapOffset ->
                                selectedIndex = rates.indices.minByOrNull { idx ->
                                    abs(indexToX(idx, size.width.toFloat()) - tapOffset.x)
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h / 2f

                    if (showCoscBand) {
                        val topCoscY = valueToY(6.0, h)
                        val bottomCoscY = valueToY(-4.0, h)
                        drawRect(
                            color = palette.coscBand,
                            topLeft = Offset(0f, topCoscY),
                            size = Size(w, (bottomCoscY - topCoscY).coerceAtLeast(1f))
                        )
                    }

                    drawLine(
                        color = palette.zeroLine,
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )

                    if (rates.size == 1) {
                        val x = indexToX(0, w)
                        val y = valueToY(rates[0], h)
                        drawCircle(
                            color = if (selectedIndex == 0) palette.textPrimary else palette.accent,
                            radius = if (selectedIndex == 0) 10f else 8f,
                            center = Offset(x, y)
                        )
                    } else {
                        val path = Path()
                        rates.forEachIndexed { idx, rate ->
                            val x = indexToX(idx, w)
                            val y = valueToY(rate, h)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path = path, color = palette.accent, style = Stroke(width = 4f, cap = StrokeCap.Round))

                        rates.forEachIndexed { idx, rate ->
                            val x = indexToX(idx, w)
                            val y = valueToY(rate, h)
                            val isSelected = idx == selectedIndex
                            val pointColor = when {
                                isSelected -> palette.textPrimary
                                rate in -4.0..6.0 -> palette.positive
                                else -> palette.accent
                            }
                            drawCircle(color = pointColor, radius = if (isSelected) 9f else 6.5f, center = Offset(x, y))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PositionSummaryCard(summaries: List<PositionSummaryItem>) {
    if (summaries.isEmpty()) return
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current

    MinimalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.positionSummaryTitle, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

            summaries.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.positionTag, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = strings.positionSummarySubtitle(item.checkpointsCount, formatSigned(item.avgOffsetSec, "s")),
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    val displayMetric = item.avgSpd?.let { formatSigned(it, "s/d") } ?: formatSigned(item.avgOffsetSec, "s")
                    val metricValue = item.avgSpd ?: item.avgOffsetSec
                    val metricColor = when {
                        item.avgSpd == null -> palette.textSecondary
                        abs(metricValue) <= 6.0 -> palette.positive
                        else -> palette.warning
                    }
                    Text(
                        text = displayMetric,
                        color = metricColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun PositionFilterBar(
    positions: List<String>,
    selectedPosition: String,
    onSelectPosition: (String) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val options = listOf(FILTER_ALL_POSITIONS) + positions.distinct()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options, key = { it }) { option ->
            val labelText = if (option == FILTER_ALL_POSITIONS) strings.filterAll else option
            FilterChip(
                selected = option == selectedPosition,
                onClick = { onSelectPosition(option) },
                label = { Text(labelText) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent
                )
            )
        }
    }
}

@Composable
fun CheckpointRow(cp: CheckpointEntity, onClick: () -> Unit, onDelete: () -> Unit) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()) }
    val watchFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    MinimalCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            cp.photoPath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = strings.dialPhotoDesc,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.cpWatchPrefix(watchFmt.format(Date(cp.watchDisplayedMillis))),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("[${cp.markerHour}h]", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (cp.isReset) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.cpResetBadge,
                            color = palette.onAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(palette.accent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = strings.cpRefPrefix(dateFmt.format(Date(cp.referenceTimeMillis)), cp.positionTag),
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
            Text(
                text = formatSigned(cp.offsetSeconds, "s"),
                color = if (abs(cp.offsetSeconds) <= 10) palette.positive else palette.warning,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = strings.cpDeleteDesc, tint = palette.textSecondary)
            }
        }
    }
}

@Composable
fun CaptureCheckpointDialog(
    capture: PendingCapture,
    onDismiss: () -> Unit,
    onSave: (watchMillis: Long, positionTag: String, isReset: Boolean) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val tags = positionTagsList()

    val cal = remember(capture.referenceMillis) {
        Calendar.getInstance().apply { timeInMillis = capture.referenceMillis }
    }
    var hourText by remember { mutableStateOf(String.format(Locale.US, "%02d", cal.get(Calendar.HOUR_OF_DAY))) }
    var minuteText by remember { mutableStateOf(String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))) }
    var secondText by remember { mutableStateOf(String.format(Locale.US, "%02d", capture.secondsValue)) }
    var selectedTag by remember(strings.language) { mutableStateOf(tags.first()) }
    var isReset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.captureDialogTitle(capture.markerHour)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { if (it.length <= 2) hourText = it.filter(Char::isDigit) },
                        label = { Text(strings.hourLabel) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { if (it.length <= 2) minuteText = it.filter(Char::isDigit) },
                        label = { Text(strings.minuteLabel) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = secondText,
                        onValueChange = { if (it.length <= 2) secondText = it.filter(Char::isDigit) },
                        label = { Text(strings.secondLabel) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(strings.positionLabel, fontSize = 12.sp, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tags) { tag ->
                        FilterChip(selected = selectedTag == tag, onClick = { selectedTag = tag }, label = { Text(tag, fontSize = 12.sp) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { isReset = !isReset }) {
                    Checkbox(checked = isReset, onCheckedChange = { isReset = it })
                    Text(strings.resetCheckboxLabel, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val h = hourText.toIntOrNull()?.coerceIn(0, 23) ?: cal.get(Calendar.HOUR_OF_DAY)
                val m = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: cal.get(Calendar.MINUTE)
                val s = secondText.toIntOrNull()?.coerceIn(0, 59) ?: capture.secondsValue

                val watchCal = Calendar.getInstance().apply {
                    timeInMillis = capture.referenceMillis
                    set(Calendar.HOUR_OF_DAY, h)
                    set(Calendar.MINUTE, m)
                    set(Calendar.SECOND, s)
                    set(Calendar.MILLISECOND, 0)
                }

                var watchMillis = watchCal.timeInMillis
                val diff = watchMillis - capture.referenceMillis
                if (diff > 43_200_000L) watchMillis -= 86_400_000L
                if (diff < -43_200_000L) watchMillis += 86_400_000L

                onSave(watchMillis, selectedTag, isReset)
            }) { Text(strings.saveAction) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelAction) } }
    )
}

@Composable
fun AddWatchDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var caliber by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addWatchTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.addWatchModelLabel) })
                OutlinedTextField(value = caliber, onValueChange = { caliber = it }, label = { Text(strings.addWatchCaliberLabel) })
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onAdd(name.trim(), caliber.ifBlank { strings.defaultCaliberFallback }.trim()) }
            ) {
                Text(strings.addAction)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelAction) } }
    )
}

@Composable
fun DeleteWatchConfirmDialog(watch: WatchEntity, onDismiss: () -> Unit, onConfirmDelete: () -> Unit) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.deleteWatchTitle) },
        text = { Text(strings.deleteWatchMessage(watch.name)) },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = palette.danger, contentColor = palette.onAccent)
            ) { Text(strings.deleteAction) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelAction) } }
    )
}
