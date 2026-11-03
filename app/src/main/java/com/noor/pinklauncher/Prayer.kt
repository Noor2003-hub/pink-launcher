package com.noor.pinklauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

// مواقيت الصلاة على طريقة وزارة الأوقاف الكويتية:
// الفجر ١٨°، العشاء ١٧٫٥°، العصر مذهب الجمهور (ظل الشيء مثله)، المغرب = الغروب
object PrayerTimes {
    private const val D2R = Math.PI / 180.0
    private fun dsin(d: Double) = sin(d * D2R)
    private fun dcos(d: Double) = cos(d * D2R)
    private fun dtan(d: Double) = tan(d * D2R)
    private fun dasin(x: Double) = asin(x) / D2R
    private fun dacos(x: Double) = acos(x) / D2R
    private fun datan2(y: Double, x: Double) = atan2(y, x) / D2R
    private fun dacot(x: Double) = atan(1.0 / x) / D2R
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    // يرجّع (الميل، معادلة الزمن)
    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(datan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
        val decl = dasin(dsin(e) * dsin(l))
        val eqt = q / 15.0 - ra
        return decl to eqt
    }

    /** يرجّع أوقات اليوم بالدقايق من نص الليل: الفجر، الشروق، الظهر، العصر، المغرب، العشاء */
    fun minutesFor(year: Int, month: Int, day: Int, lat: Double, lon: Double, tz: Double = 3.0): IntArray {
        val jd = julian(year, month, day) - lon / (15.0 * 24.0)
        fun midDay(t: Double) = fixHour(12.0 - sunPosition(jd + t).second)
        fun angleTime(angle: Double, t: Double, ccw: Boolean): Double {
            val decl = sunPosition(jd + t).first
            val noon = midDay(t)
            val tt = dacos((-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))) / 15.0
            return if (ccw) noon - tt else noon + tt
        }
        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jd + t).first
            val angle = -dacot(factor + dtan(abs(lat - decl)))
            return angleTime(angle, t, false)
        }
        val raw = doubleArrayOf(
            angleTime(18.0, 5.0 / 24, true),
            angleTime(0.833, 6.0 / 24, true),
            midDay(12.0 / 24),
            asrTime(1.0, 13.0 / 24),
            angleTime(0.833, 18.0 / 24, false),
            angleTime(17.5, 18.0 / 24, false),
        )
        return IntArray(6) { i -> floor((raw[i] + tz - lon / 15.0) * 60.0 + 0.5).toInt() }
    }

    val names = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
}

data class PrayerMoment(val name: String, val atMillis: Long)

/** الصلاة اللي فاتت والصلاة الجاية (من غير الشروق) */
fun prevNextPrayer(nowMillis: Long, lat: Double, lon: Double): Pair<PrayerMoment, PrayerMoment> {
    // نستخدم توقيت الشاشة نفسها، عشان العداد يمشي مع الساعة اللي ظاهرة عليها
    val kw = TimeZone.getDefault()
    val list = mutableListOf<PrayerMoment>()
    for (offset in -1..1) {
        val day = Calendar.getInstance(kw).apply { timeInMillis = nowMillis; add(Calendar.DAY_OF_MONTH, offset) }
        val y = day.get(Calendar.YEAR)
        val m = day.get(Calendar.MONTH) + 1
        val d = day.get(Calendar.DAY_OF_MONTH)
        val mins = PrayerTimes.minutesFor(y, m, d, lat, lon)
        for (i in mins.indices) {
            if (i == 1) continue // الشروق مش صلاة
            val c = Calendar.getInstance(kw).apply {
                clear()
                set(y, m - 1, d, 0, 0, 0)
                add(Calendar.MINUTE, mins[i])
            }
            list.add(PrayerMoment(PrayerTimes.names[i], c.timeInMillis))
        }
    }
    val nextIdx = list.indexOfFirst { it.atMillis > nowMillis }.coerceAtLeast(1)
    return list[nextIdx - 1] to list[nextIdx]
}

private fun arabicClock(millis: Long): String {
    val c = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = millis }
    val h = c.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    val m = c.get(Calendar.MINUTE)
    val ampm = if (c.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
    return toArabicDigits(h) + ":" + toArabicDigits(m).padStart(2, '٠') + " " + ampm
}

@Composable
fun PrayerPanel(loc: CarLocation?, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - (now % 1000L))
        }
    }
    val lat = loc?.lat ?: 29.3759
    val lon = loc?.lon ?: 47.9774
    val (prev, next) = prevNextPrayer(now, lat, lon)
    val left = ((next.atMillis - now) / 1000L).coerceAtLeast(0)
    val countdown = String.format(Locale.US, "%02d:%02d:%02d", left / 3600, (left % 3600) / 60, left % 60)
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier
            .shadow(12.dp, shape, ambientColor = p.shadow, spotColor = p.shadow)
            .clip(shape)
            .background(if (p.dark) DarkPal.glass else LightPal.glass)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(prev.name, 17.sp, color = p.muted, modifier = Modifier.width(96.dp), maxLines = 1)
                T(arabicClock(prev.atMillis), 17.sp, color = p.muted, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(next.name, 25.sp, weight = 600, modifier = Modifier.width(96.dp), maxLines = 1)
                T(arabicClock(next.atMillis), 25.sp, weight = 500, color = p.accentText, maxLines = 1)
            }
        }
        Box(Modifier.width(1.dp).height(56.dp).background(p.goldLine))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T("باقي على ${next.name}", 14.sp, color = p.gold2, maxLines = 1)
            T(countdown, 34.sp, weight = 300, letterSpacing = 1.sp, maxLines = 1)
        }
    }
}
