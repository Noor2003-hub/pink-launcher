package com.noor.pinklauncher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

// ---------------- الخطوات ----------------
object StepsStore {
    val defaultStart = listOf(
        "ظبّطي الكرسي والمرايات",
        "البسي الحزام",
        "اتأكدي إن الجير على P ودوسي فرامل",
        "شغّلي العربية",
        "وإنتِ دايسة فرامل حطي D (أو R)",
        "نزّلي الهاند بريك",
        "بصّي في المرايات وشغّلي الإشارة",
        "شيلي رجلك من الفرامل بالراحة",
    )
    val defaultStop = listOf(
        "شغّلي الإشارة واركني جنب الرصيف",
        "دوسي فرامل لحد ما تقفي خالص",
        "وإنتِ دايسة فرامل حطي N",
        "ارفعي الهاند بريك",
        "حطي P",
        "اطفي العربية",
        "شيلي رجلك من الفرامل",
        "اقلعي الحزام وبصّي في المراية قبل ما تفتحي الباب",
    )

    private fun key(which: Int) = if (which == 0) "start" else "stop"

    fun load(ctx: Context, which: Int): List<String> {
        val prefs = ctx.getSharedPreferences("steps", Context.MODE_PRIVATE)
        val raw = prefs.getString(key(which), null) ?: return if (which == 0) defaultStart else defaultStop
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        } catch (e: Exception) {
            if (which == 0) defaultStart else defaultStop
        }
    }

    fun save(ctx: Context, which: Int, steps: List<String>) {
        val arr = JSONArray()
        steps.forEach { arr.put(it) }
        ctx.getSharedPreferences("steps", Context.MODE_PRIVATE).edit().putString(key(which), arr.toString()).apply()
    }
}

// ---------------- الطقس ----------------
data class WeatherNow(val temp: Int, val code: Int, val max: Int, val min: Int)

object WeatherRepo {
    fun cached(ctx: Context): WeatherNow? {
        val p = ctx.getSharedPreferences("weather", Context.MODE_PRIVATE)
        if (!p.contains("temp")) return null
        return WeatherNow(p.getInt("temp", 0), p.getInt("code", 0), p.getInt("max", 0), p.getInt("min", 0))
    }

    suspend fun fetch(ctx: Context, lat: Double, lon: Double): WeatherNow? = withContext(Dispatchers.IO) {
        try {
            val url = URL(
                String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
                    lat, lon,
                )
            )
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val json = JSONObject(text)
            val cur = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val w = WeatherNow(
                temp = cur.getDouble("temperature_2m").roundToInt(),
                code = cur.getInt("weather_code"),
                max = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                min = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            )
            ctx.getSharedPreferences("weather", Context.MODE_PRIVATE).edit()
                .putInt("temp", w.temp).putInt("code", w.code).putInt("max", w.max).putInt("min", w.min)
                .apply()
            w
        } catch (e: Exception) {
            null
        }
    }

    fun describe(code: Int): Pair<String, ImageVector> = when (code) {
        0 -> "صافي" to Icons.Outlined.WbSunny
        1, 2 -> "غائم جزئياً" to Icons.Outlined.WbCloudy
        3 -> "غائم" to Icons.Outlined.Cloud
        45, 48 -> "ضباب" to Icons.Outlined.Cloud
        in 51..67, in 80..82 -> "مطر" to Icons.Outlined.Umbrella
        in 71..77, 85, 86 -> "برد" to Icons.Outlined.AcUnit
        in 95..99 -> "عواصف" to Icons.Outlined.FlashOn
        else -> "الطقس" to Icons.Outlined.WbSunny
    }
}

// ---------------- فتح التطبيقات ----------------
data class AppEntry(val label: String, val pkg: String, val icon: Drawable?)

object AppActions {
    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    fun allApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        return pm.queryIntentActivities(launcherIntent(), 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    private fun findPkg(ctx: Context, preferred: List<String>, keywords: List<String>): String? {
        val pm = ctx.packageManager
        preferred.firstOrNull { pm.getLaunchIntentForPackage(it) != null }?.let { return it }
        @Suppress("DEPRECATION")
        val all = pm.queryIntentActivities(launcherIntent(), 0)
        for (kw in keywords) {
            val k = kw.lowercase()
            all.firstOrNull {
                val pkg = it.activityInfo.packageName
                pkg != ctx.packageName &&
                    (pkg.lowercase().contains(k) || it.loadLabel(pm).toString().lowercase().contains(k))
            }?.let { return it.activityInfo.packageName }
        }
        return null
    }

    fun openPkg(ctx: Context, pkg: String): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(ctx, intent)
    }

    private fun start(ctx: Context, intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    fun carPlay(ctx: Context, quiet: Boolean = false) {
        val pkg = findPkg(ctx, emptyList(), listOf("zlink", "carplay", "autolink", "tlink"))
        if (pkg == null || !openPkg(ctx, pkg)) {
            if (!quiet) toast(ctx, "مش لاقية تطبيق ZLink. افتحيه من التطبيقات.")
        }
    }

    fun youtube(ctx: Context) {
        val pkg = findPkg(ctx, listOf("com.google.android.youtube"), listOf("youtube", "يوتيوب"))
        if (pkg == null || !openPkg(ctx, pkg)) {
            if (!start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com")))) toast(ctx, "يوتيوب مش متسطب")
        }
    }

    fun maps(ctx: Context) {
        val pkg = findPkg(ctx, listOf("com.google.android.apps.maps", "com.waze"), listOf("maps", "waze", "خرائط"))
        if (pkg == null || !openPkg(ctx, pkg)) {
            if (!start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")))) toast(ctx, "مفيش تطبيق خرائط")
        }
    }

    fun music(ctx: Context) {
        val selector = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
        if (start(ctx, selector)) return
        val pkg = findPkg(ctx, emptyList(), listOf("music", "موسيقى", "player"))
        if (pkg == null || !openPkg(ctx, pkg)) toast(ctx, "مش لاقية تطبيق موسيقى")
    }

    fun bluetooth(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
    }

    fun wifi(ctx: Context) {
        if (!start(ctx, Intent(Settings.Panel.ACTION_WIFI))) {
            if (!start(ctx, Intent(Settings.ACTION_WIFI_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
        }
    }

    fun settings(ctx: Context) {
        start(ctx, Intent(Settings.ACTION_SETTINGS))
    }

    fun homeSettings(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_HOME_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
    }
}

data class CarLocation(val lat: Double, val lon: Double, val bearing: Float, val kmh: Int)
