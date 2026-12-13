package com.example.twelvewatchtracker

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Locale

data class CalculatedStats(
    val currentOffsetSec: Double?,
    val dailyRateSpd: Double?,
    val averageSpd: Double?,
    val historyRates: List<Double>
)

data class PendingCapture(
    val referenceMillis: Long,
    val markerHour: Int,
    val secondsValue: Int
)

object NtpTimeProvider {
    private var baseReferenceMillis: Long = System.currentTimeMillis()
    private var baseElapsedRealtime: Long = SystemClock.elapsedRealtime()
    var isSynced by mutableStateOf(false)
        private set

    fun nowMillis(): Long {
        return baseReferenceMillis + (SystemClock.elapsedRealtime() - baseElapsedRealtime)
    }

    suspend fun syncWithNtp(host: String = "pool.ntp.org"): Boolean = withContext(Dispatchers.IO) {
        try {
            val address = InetAddress.getByName(host)
            val buffer = ByteArray(48)
            buffer[0] = 0x1B

            val socket = DatagramSocket()
            socket.soTimeout = 3000
            val request = DatagramPacket(buffer, buffer.size, address, 123)

            val elapsed1 = SystemClock.elapsedRealtime()
            socket.send(request)

            val response = DatagramPacket(buffer, buffer.size)
            socket.receive(response)
            val elapsed2 = SystemClock.elapsedRealtime()
            socket.close()

            val roundTrip = elapsed2 - elapsed1
            val seconds = ((buffer[40].toLong() and 0xFF) shl 24) or
                    ((buffer[41].toLong() and 0xFF) shl 16) or
                    ((buffer[42].toLong() and 0xFF) shl 8) or
                    (buffer[43].toLong() and 0xFF)
            val fraction = ((buffer[44].toLong() and 0xFF) shl 24) or
                    ((buffer[45].toLong() and 0xFF) shl 16) or
                    ((buffer[46].toLong() and 0xFF) shl 8) or
                    (buffer[47].toLong() and 0xFF)

            val ntpTime = ((seconds - 2208988800L) * 1000L) + ((fraction * 1000L) ushr 32)
            baseReferenceMillis = ntpTime + (roundTrip / 2)
            baseElapsedRealtime = elapsed2
            isSynced = true
            true
        } catch (_: Exception) {
            isSynced = false
            false
        }
    }
}

fun calculateWatchStats(checkpoints: List<CheckpointEntity>): CalculatedStats {
    if (checkpoints.isEmpty()) return CalculatedStats(null, null, null, emptyList())

    val sorted = checkpoints.sortedBy { it.referenceTimeMillis }
    val latest = sorted.last()

    val cycleStartIndex = sorted.indexOfLast { it.isReset }.let { if (it == -1) 0 else it }
    val cycle = sorted.subList(cycleStartIndex, sorted.size)

    val rates = mutableListOf<Double>()
    for (i in 1 until cycle.size) {
        val prev = cycle[i - 1]
        val curr = cycle[i]
        val elapsedDays = (curr.referenceTimeMillis - prev.referenceTimeMillis) / 86_400_000.0
        if (elapsedDays > 0.0001) {
            val deltaOffset = curr.offsetSeconds - prev.offsetSeconds
            rates.add(deltaOffset / elapsedDays)
        }
    }

    val avgSpd = if (cycle.size >= 2) {
        val first = cycle.first()
        val totalDays = (latest.referenceTimeMillis - first.referenceTimeMillis) / 86_400_000.0
        if (totalDays > 0.0001) (latest.offsetSeconds - first.offsetSeconds) / totalDays else null
    } else null

    return CalculatedStats(
        currentOffsetSec = latest.offsetSeconds,
        dailyRateSpd = rates.lastOrNull(),
        averageSpd = avgSpd,
        historyRates = rates
    )
}

fun formatSigned(value: Double, suffix: String): String {
    val sign = if (value > 0.05) "+" else ""
    return String.format(Locale.US, "%s%.1f %s", sign, value, suffix)
}
