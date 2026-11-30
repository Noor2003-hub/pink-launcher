package com.noor.pinklauncher

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.mutableIntStateOf
import java.util.Calendar

/** سجل صغير لكل اللي بيحصل وقت تشغيل العربية، عشان نعرف المشكلة فين من غير أدوات. */
object DiagLog {
    private var prefs: android.content.SharedPreferences? = null
    private val lines = ArrayDeque<String>()
    val version = mutableIntStateOf(0)

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.applicationContext.getSharedPreferences("diag", Context.MODE_PRIVATE)
        prefs!!.getString("log", "")!!.split('\n').filter { it.isNotBlank() }.forEach { lines.addLast(it) }
        add("--- التطبيق بدأ من الأول")
    }

    fun add(msg: String) {
        val c = TimeSync.calendar()
        val t = "%02d:%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
        val up = SystemClock.uptimeMillis() / 1000
        lines.addFirst("$t (+${up}s) $msg")
        while (lines.size > 60) lines.removeLast()
        prefs?.edit()?.putString("log", lines.joinToString("\n"))?.apply()
        version.intValue++
    }

    fun all(): List<String> = lines.toList()
    fun clear() { lines.clear(); prefs?.edit()?.remove("log")?.apply(); version.intValue++ }
}
