package com.example.twelvewatchtracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckpointDetailScreen(
    checkpoint: CheckpointEntity,
    onBack: () -> Unit,
    onSave: (CheckpointEntity) -> Unit,
    onDelete: (CheckpointEntity) -> Unit
) {
    val palette = LocalWatchPalette.current
    val strings = LocalAppStrings.current
    val tags = positionTagsList()

    val watchCal = remember(checkpoint.watchDisplayedMillis) {
        Calendar.getInstance().apply { timeInMillis = checkpoint.watchDisplayedMillis }
    }

    var hourText by remember(checkpoint.id) {
        mutableStateOf(String.format(Locale.US, "%02d", watchCal.get(Calendar.HOUR_OF_DAY)))
    }
    var minuteText by remember(checkpoint.id) {
        mutableStateOf(String.format(Locale.US, "%02d", watchCal.get(Calendar.MINUTE)))
    }
    var secondText by remember(checkpoint.id) {
        mutableStateOf(String.format(Locale.US, "%02d", watchCal.get(Calendar.SECOND)))
    }
    var selectedTag by remember(checkpoint.id) { mutableStateOf(checkpoint.positionTag) }
    var isReset by remember(checkpoint.id) { mutableStateOf(checkpoint.isReset) }
    var photoPath by remember(checkpoint.id) { mutableStateOf(checkpoint.photoPath) }

    val fullFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm:ss.S", Locale.getDefault()) }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(strings.checkpointDetailTitle, color = palette.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backDesc, tint = palette.textPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { onDelete(checkpoint) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, tint = palette.danger)
                    }
                    IconButton(
                        onClick = {
                            val h = hourText.toIntOrNull()?.coerceIn(0, 23) ?: watchCal.get(Calendar.HOUR_OF_DAY)
                            val m = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: watchCal.get(Calendar.MINUTE)
                            val s = secondText.toIntOrNull()?.coerceIn(0, 59) ?: watchCal.get(Calendar.SECOND)

                            val updatedCal = Calendar.getInstance().apply {
                                timeInMillis = checkpoint.referenceTimeMillis
                                set(Calendar.HOUR_OF_DAY, h)
                                set(Calendar.MINUTE, m)
                                set(Calendar.SECOND, s)
                                set(Calendar.MILLISECOND, 0)
                            }

                            var updatedMillis = updatedCal.timeInMillis
                            val diff = updatedMillis - checkpoint.referenceTimeMillis
                            if (diff > 43_200_000L) updatedMillis -= 86_400_000L
                            if (diff < -43_200_000L) updatedMillis += 86_400_000L

                            onSave(
                                checkpoint.copy(
                                    watchDisplayedMillis = updatedMillis,
                                    positionTag = selectedTag,
                                    isReset = isReset,
                                    photoPath = photoPath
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
            photoPath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    item {
                        MinimalCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = strings.dialPhotoDesc,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(240.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                TextButton(
                                    onClick = {
                                        file.delete()
                                        photoPath = null
                                    }
                                ) {
                                    Text(strings.deletePhotoAction, color = palette.danger, fontSize = 12.sp)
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(strings.referenceTimeLabel, color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            text = fullFmt.format(Date(checkpoint.referenceTimeMillis)),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(strings.offsetLabel, color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            text = strings.offsetMarkerSummary(formatSigned(checkpoint.offsetSeconds, "s"), checkpoint.markerHour),
                            color = palette.accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            item {
                MinimalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(strings.watchReadingLabel, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = hourText,
                                onValueChange = { if (it.length <= 2) hourText = it.filter(Char::isDigit) },
                                label = { Text(strings.hourLabel) },
                                modifier = Modifier.weight(1f)
                            )
                            Text(":", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            OutlinedTextField(
                                value = minuteText,
                                onValueChange = { if (it.length <= 2) minuteText = it.filter(Char::isDigit) },
                                label = { Text(strings.minuteLabel) },
                                modifier = Modifier.weight(1f)
                            )
                            Text(":", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            OutlinedTextField(
                                value = secondText,
                                onValueChange = { if (it.length <= 2) secondText = it.filter(Char::isDigit) },
                                label = { Text(strings.secondLabel) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(strings.positionLabel, color = palette.textSecondary, fontSize = 12.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(tags) { tag ->
                                FilterChip(
                                    selected = selectedTag == tag,
                                    onClick = { selectedTag = tag },
                                    label = { Text(tag, fontSize = 12.sp) }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { isReset = !isReset }
                        ) {
                            Checkbox(checked = isReset, onCheckedChange = { isReset = it })
                            Text(strings.checkpointResetLabel, color = palette.textPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
