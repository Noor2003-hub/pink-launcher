package com.noor.pinklauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

// ======================= بيانات المشوار =======================
data class TripInfo(val startMillis: Long = 0L, val distanceM: Float = 0f, val active: Boolean = false)

private fun arNum(s: String): String = s.map {
    when (it) {
        in '0'..'9' -> "٠١٢٣٤٥٦٧٨٩"[it - '0']
        '.' -> '٫'
        else -> it
    }
}.joinToString("")

// ======================= الويدجت اللي في النص =======================
@Composable
fun MiddleWidget(loc: CarLocation?, trip: TripInfo, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(5_000)
        }
    }
    val elapsed = if (trip.active) (now - trip.startMillis).coerceAtLeast(0) else 0L
    val mins = (elapsed / 60_000L).toInt()
    val duration = if (mins < 60) "${arNum(mins.toString())} د" else "${arNum((mins / 60).toString())} س ${arNum((mins % 60).toString())} د"
    val km = trip.distanceM / 1000f
    val distance = "${arNum(String.format(Locale.US, "%.1f", km))} كم"
    val hours = elapsed / 3_600_000.0
    val avg = if (hours > 0.01 && trip.distanceM > 50f) (km / hours).roundToInt() else 0
    val avgText = "${arNum(avg.toString())} كم/س"
    val kmh = loc?.kmh ?: 0

    Box(modifier.glass(p)) {
        Column(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 128.dp)) {
            T("مشوارك", 18.sp, weight = 500, color = p.gold2)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T("$kmh", 92.sp, weight = 200, tight = true, maxLines = 1, letterSpacing = (-3).sp)
                    T("كم/س", 16.sp, color = p.muted)
                }
                Spacer(Modifier.width(20.dp))
                Box(Modifier.width(1.dp).height(108.dp).background(p.goldLine))
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatRow("المدة", duration)
                    StatRow("المسافة", distance)
                    StatRow("المتوسط", avgText)
                }
            }
            Spacer(Modifier.height(14.dp))
            DrivingScene(
                kmh = kmh,
                dark = p.dark,
                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)),
            )
        }

        PrayerPanel(loc, Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth())
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        T(label, 17.sp, color = p.muted, maxLines = 1)
        T(value, 24.sp, weight = 400, maxLines = 1)
    }
}
