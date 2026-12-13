package com.example.twelvewatchtracker

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first

class WatchTrackerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = WatchDatabase.getInstance(context).watchDao()
        val watches = dao.observeWatches().first()
        val prefs = context.getSharedPreferences("twelve_ui_prefs", Context.MODE_PRIVATE)
        val savedWatchId = prefs.getString("selected_watch_id", null)
        val strings = stringsForLanguage(AppLanguage.fromCode(prefs.getString("app_language", null)))

        val activeWatch = watches.find { it.id == savedWatchId } ?: watches.firstOrNull()
        val checkpoints = if (activeWatch != null) {
            dao.observeCheckpointsForWatch(activeWatch.id).first()
        } else {
            emptyList()
        }
        val stats = calculateWatchStats(checkpoints)

        val rateText = (stats.dailyRateSpd ?: stats.averageSpd)?.let { formatSigned(it, "s/d") } ?: "—"
        val offsetText = stats.currentOffsetSec?.let { formatSigned(it, "s") } ?: "—"

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            WidgetContent(
                watchName = activeWatch?.name ?: strings.widgetNoWatches,
                rateLabel = strings.widgetRateLabel,
                rateText = rateText,
                offsetLabel = strings.widgetOffsetLabel,
                offsetText = offsetText,
                openAppIntent = openAppIntent
            )
        }
    }
}

@Composable
private fun WidgetContent(
    watchName: String,
    rateLabel: String,
    rateText: String,
    offsetLabel: String,
    offsetText: String,
    openAppIntent: Intent
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF161920)))
            .padding(12.dp)
            .clickable(actionStartActivity(openAppIntent)),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = watchName,
            maxLines = 1,
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(text = rateLabel, style = TextStyle(color = ColorProvider(Color.Gray), fontSize = 11.sp))
                Text(
                    text = rateText,
                    style = TextStyle(color = ColorProvider(Color(0xFFE5A93B)), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = offsetLabel, style = TextStyle(color = ColorProvider(Color.Gray), fontSize = 11.sp))
                Text(
                    text = offsetText,
                    style = TextStyle(color = ColorProvider(Color.LightGray), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

class WatchTrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WatchTrackerWidget()
}

suspend fun refreshWatchTrackerWidget(context: Context, selectedWatchId: String? = null) {
    val prefs = context.getSharedPreferences("twelve_ui_prefs", Context.MODE_PRIVATE)
    if (selectedWatchId != null) {
        prefs.edit().putString("selected_watch_id", selectedWatchId).apply()
    }
    val manager = GlanceAppWidgetManager(context)
    val ids = manager.getGlanceIds(WatchTrackerWidget::class.java)
    ids.forEach { id ->
        WatchTrackerWidget().update(context, id)
    }
}
