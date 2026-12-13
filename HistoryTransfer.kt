package com.example.twelvewatchtracker

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ExportFormat(val extension: String, val mimeType: String, val title: String) {
    CSV("csv", "text/csv", "CSV"),
    JSON("json", "application/json", "JSON")
}

data class ImportResult(
    val importedCount: Int,
    val skippedCount: Int
)

object HistoryExporter {
    fun exportAndShare(
        context: Context,
        watch: WatchEntity,
        checkpoints: List<CheckpointEntity>,
        format: ExportFormat
    ) {
        val content = when (format) {
            ExportFormat.CSV -> buildCsv(watch, checkpoints)
            ExportFormat.JSON -> buildJson(watch, checkpoints)
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = watch.name.replace(Regex("[^a-zA-Z0-9_-]+"), "_").ifBlank { "watch" }
        val fileName = "${safeName}_checkpoints_${System.currentTimeMillis()}.${format.extension}"
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "История хода: ${watch.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(shareIntent, "Экспорт истории (${format.title})").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun buildCsv(watch: WatchEntity, checkpoints: List<CheckpointEntity>): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("watch_name,caliber,checkpoint_id,reference_iso,watch_iso,offset_seconds,position_tag,marker_hour,is_reset")

        checkpoints.sortedBy { it.referenceTimeMillis }.forEach { cp ->
            val refIso = isoFmt.format(Date(cp.referenceTimeMillis))
            val watchIso = isoFmt.format(Date(cp.watchDisplayedMillis))
            val offsetStr = String.format(Locale.US, "%.3f", cp.offsetSeconds)
            sb.appendLine(
                listOf(
                    escapeCsv(watch.name),
                    escapeCsv(watch.caliber),
                    escapeCsv(cp.id),
                    escapeCsv(refIso),
                    escapeCsv(watchIso),
                    offsetStr,
                    escapeCsv(cp.positionTag),
                    cp.markerHour.toString(),
                    cp.isReset.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun buildJson(watch: WatchEntity, checkpoints: List<CheckpointEntity>): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        val root = JSONObject().apply {
            put("watch_id", watch.id)
            put("watch_name", watch.name)
            put("caliber", watch.caliber)
            put("frequency_bph", watch.frequencyBph)
            put("power_reserve_hours", watch.powerReserveHours)
            put("exported_at", isoFmt.format(Date()))
        }

        val itemsArray = JSONArray()
        checkpoints.sortedBy { it.referenceTimeMillis }.forEach { cp ->
            val item = JSONObject().apply {
                put("id", cp.id)
                put("reference_time_millis", cp.referenceTimeMillis)
                put("reference_iso", isoFmt.format(Date(cp.referenceTimeMillis)))
                put("watch_displayed_millis", cp.watchDisplayedMillis)
                put("watch_iso", isoFmt.format(Date(cp.watchDisplayedMillis)))
                put("offset_seconds", cp.offsetSeconds)
                put("position_tag", cp.positionTag)
                put("marker_hour", cp.markerHour)
                put("is_reset", cp.isReset)
            }
            itemsArray.put(item)
        }
        root.put("checkpoints", itemsArray)
        return root.toString(2)
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace(""", """")
        return ""$clean""
    }
}

object HistoryImporter {
    private val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        targetWatchId: String,
        dao: WatchDao
    ): Result<ImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Не удалось открыть файл")

            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) error("Файл пуст")

            val (entities, skipped) = if (trimmed.startsWith("{")) {
                parseJson(trimmed, targetWatchId)
            } else {
                parseCsv(trimmed, targetWatchId)
            }

            if (entities.isNotEmpty()) {
                dao.insertCheckpoints(entities)
            }

            ImportResult(importedCount = entities.size, skippedCount = skipped)
        }
    }

    private fun parseJson(jsonText: String, targetWatchId: String): Pair<List<CheckpointEntity>, Int> {
        val root = JSONObject(jsonText)
        val array = root.optJSONArray("checkpoints") ?: error("В JSON отсутствует массив checkpoints")

        val entities = mutableListOf<CheckpointEntity>()
        var skipped = 0

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
            if (obj == null) {
                skipped++
                continue
            }

            val refMillis = obj.optLong("reference_time_millis", 0L).takeIf { it > 0L }
                ?: parseIsoToMillis(obj.optString("reference_iso"))
            val watchMillis = obj.optLong("watch_displayed_millis", 0L).takeIf { it > 0L }
                ?: parseIsoToMillis(obj.optString("watch_iso"))

            if (refMillis == null || watchMillis == null) {
                skipped++
                continue
            }

            entities += CheckpointEntity(
                id = obj.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                watchId = targetWatchId,
                referenceTimeMillis = refMillis,
                watchDisplayedMillis = watchMillis,
                positionTag = obj.optString("position_tag").ifBlank { "На руке" },
                markerHour = obj.optInt("marker_hour", 12).coerceIn(1, 12),
                isReset = obj.optBoolean("is_reset", false),
                photoPath = null
            )
        }

        return entities to skipped
    }

    private fun parseCsv(csvText: String, targetWatchId: String): Pair<List<CheckpointEntity>, Int> {
        val lines = csvText.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) error("В CSV нет данных замеров")

        val entities = mutableListOf<CheckpointEntity>()
        var skipped = 0

        for (line in lines.drop(1)) {
            val cols = splitCsvLine(line)
            if (cols.size < 9) {
                skipped++
                continue
            }

            val refMillis = parseIsoToMillis(cols[3])
            val watchMillis = parseIsoToMillis(cols[4])
            if (refMillis == null || watchMillis == null) {
                skipped++
                continue
            }

            entities += CheckpointEntity(
                id = UUID.randomUUID().toString(),
                watchId = targetWatchId,
                referenceTimeMillis = refMillis,
                watchDisplayedMillis = watchMillis,
                positionTag = cols[6].ifBlank { "На руке" },
                markerHour = cols[7].toIntOrNull()?.coerceIn(1, 12) ?: 12,
                isReset = cols[8].toBooleanStrictOrNull() ?: false,
                photoPath = null
            )
        }

        return entities to skipped
    }

    private fun parseIsoToMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            isoFmt.parse(iso)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
