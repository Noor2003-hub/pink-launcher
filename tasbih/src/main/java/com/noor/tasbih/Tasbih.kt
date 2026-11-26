package com.noor.tasbih

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/** حالة العداد كلها في مكان واحد، ومحفوظة عشان متضيعش لو العربية طفت. */
object Tasbih {
    private lateinit var prefs: SharedPreferences
    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<() -> Unit>()

    fun init(ctx: Context) {
        if (!::prefs.isInitialized) prefs = ctx.applicationContext.getSharedPreferences("tasbih", Context.MODE_PRIVATE)
    }

    var count: Int
        get() = prefs.getInt("count", 0)
        set(v) { prefs.edit().putInt("count", v.coerceIn(0, 9999)).apply(); changed() }

    /** وضع التسبيح شغال؟ لو مقفول، الزراير بترجع طبيعية خالص. */
    var active: Boolean
        get() = prefs.getBoolean("active", true)
        set(v) { prefs.edit().putBoolean("active", v).apply(); changed() }

    var showBubble: Boolean
        get() = prefs.getBoolean("bubble", true)
        set(v) { prefs.edit().putBoolean("bubble", v).apply(); changed() }

    var plusKey: Int
        get() = prefs.getInt("plus_key", KeyEvent.KEYCODE_MEDIA_NEXT)
        set(v) { prefs.edit().putInt("plus_key", v).apply(); changed() }

    var minusKey: Int
        get() = prefs.getInt("minus_key", KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        set(v) { prefs.edit().putInt("minus_key", v).apply(); changed() }

    var bubbleX: Int
        get() = prefs.getInt("bx", -1)
        set(v) { prefs.edit().putInt("bx", v).apply() }

    var bubbleY: Int
        get() = prefs.getInt("by", -1)
        set(v) { prefs.edit().putInt("by", v).apply() }

    /** لو مش null: الزرار الجاي اللي هيتداس هيتحفظ كزرار زيادة ("plus") أو نقصان ("minus"). */
    var learning: String? = null
        set(v) { field = v; changed() }

    /** الخدمة شغالة دلوقتي؟ */
    var serviceOn = false
        set(v) { field = v; changed() }

    /** آخر الزراير اللي وصلت للتطبيق، عشان نختبر زراير الدركسيون. */
    val recentKeys = ArrayDeque<String>()

    fun logKey(code: Int, source: String = "زرار") {
        log("$source: ${keyName(code)}  ($code)")
    }

    fun log(line: String) {
        recentKeys.addFirst(line)
        while (recentKeys.size > 12) recentKeys.removeLast()
        changed()
    }

    fun inc() { count = count + 1 }
    fun dec() { count = count - 1 }
    fun reset() { count = 0 }

    fun keyName(code: Int): String = when (code) {
        KeyEvent.KEYCODE_MEDIA_NEXT -> "التالي"
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "السابق"
        KeyEvent.KEYCODE_VOLUME_UP -> "تعلية الصوت"
        KeyEvent.KEYCODE_VOLUME_DOWN -> "توطية الصوت"
        KeyEvent.KEYCODE_VOLUME_MUTE -> "كتم الصوت"
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "تشغيل/إيقاف"
        KeyEvent.KEYCODE_MEDIA_PLAY -> "تشغيل"
        KeyEvent.KEYCODE_MEDIA_PAUSE -> "إيقاف"
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "تقديم"
        KeyEvent.KEYCODE_MEDIA_REWIND -> "ترجيع"
        KeyEvent.KEYCODE_CALL -> "مكالمة"
        KeyEvent.KEYCODE_ENDCALL -> "إنهاء مكالمة"
        KeyEvent.KEYCODE_HEADSETHOOK -> "زرار السماعة"
        KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_ASSIST -> "المساعد الصوتي"
        else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
    }

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    private fun changed() {
        if (Looper.myLooper() == Looper.getMainLooper()) listeners.toList().forEach { it() }
        else main.post { listeners.toList().forEach { it() } }
    }
}

/** أرقام عربية: 33 → ٣٣ */
fun arabicDigits(n: Int): String = n.toString().map { if (it.isDigit()) "٠١٢٣٤٥٦٧٨٩"[it - '0'] else it }.joinToString("")
