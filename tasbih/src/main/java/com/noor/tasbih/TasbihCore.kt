package com.noor.tasbih

import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager

/**
 * قلب العداد: بيقرأ زراير الدركسيون حتى والتطبيق مقفول:
 * ضغطة سريعة على زرار الزيادة/النقصان = تسبيحة، ضغطة مطولة = شغل الزرار الأصلي.
 * وبتعرض الدايرة فوق أي حاجة على الشاشة.
 */
class TasbihCore(private val ctx: Context) {

    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var audio: AudioManager
    private var bubble: BubbleView? = null
    private var lp: WindowManager.LayoutParams? = null

    // الزرار اللي متداس دلوقتي
    private var heldCode = -1
    private var heldSource = ""
    private var downTime = 0L
    private var longFired = false
    private val consumed = mutableSetOf<Int>()
    private var media: MediaKeys? = null

    private val longPress = Runnable {
        longFired = true
        val code = heldCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            volumeRepeat.run()
        } else {
            sendOriginal(code)
        }
    }

    // لو زرار الصوت متعين للتسبيح: الضغطة المطولة تعلي/توطي باستمرار
    private val volumeRepeat = object : Runnable {
        override fun run() {
            val dir = if (heldCode == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            audio.adjustSuggestedStreamVolume(dir, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
            main.postDelayed(this, 160)
        }
    }

    private val onChange: () -> Unit = { refreshBubble(); syncMedia() }

    fun refresh() { refreshBubble(); syncMedia() }

    fun start() {
        Tasbih.init(ctx)
        wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        media = MediaKeys(ctx) { code, down, repeat, time -> handleKey(code, down, repeat, time, "ميديا") }
        Tasbih.serviceOn = true
        Probe.startBroadcasts(ctx)
        Tasbih.log("العداد اشتغل")
        Tasbih.addListener(onChange)
        refreshBubble()
        syncMedia()
    }

    /** طول ما التسبيح شغال، بناخد زراير الميديا. لما يتقفل، بنسيبها. */
    /** الشاشة الوردية بتوقف الزراير مؤقتًا وهي بتشغّل الأدعية، عشان صوتنا الصامت ميسكتهاش. */
    var keysPaused = false
        set(v) { field = v; syncMedia() }

    private fun syncMedia() {
        val m = media ?: return
        val want = Tasbih.active && !keysPaused
        if (want && !m.running) m.start()
        else if (!want && m.running) m.stop()
    }

    fun onKeyEvent(e: KeyEvent): Boolean =
        handleKey(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.repeatCount, e.eventTime, "زرار")

    private val isMediaPair = { c: Int ->
        c == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD || c == KeyEvent.KEYCODE_MEDIA_REWIND
    }

    /** كل الزراير بتعدي من هنا، سواء جت كزرار عادي أو من الميديا. */
    private fun handleKey(code: Int, down: Boolean, repeat: Int, time: Long, source: String): Boolean {
        if (down && repeat == 0) Tasbih.logKey(code, source)

        // وضع "تعلّم الزرار"
        val learn = Tasbih.learning
        if (learn != null && down && repeat == 0) {
            if (learn == "plus") Tasbih.plusKey = code else Tasbih.minusKey = code
            Tasbih.learning = null
            consumed += code
            return true
        }

        // أي UP لزرار احنا أخدنا الـ DOWN بتاعه لازم ناخده هو كمان
        if (!down && consumed.remove(code)) {
            if (code == heldCode) {
                main.removeCallbacks(longPress)
                main.removeCallbacks(volumeRepeat)
                if (!longFired) {
                    // لو الشاشة بتبعت الضغطة والفلتة مع بعض، بنحسب المدة من وقت الزرار نفسه
                    if (time - downTime >= LONG_MS) sendOriginal(code)
                    else {
                        if (code == Tasbih.plusKey) Tasbih.inc() else if (code == Tasbih.minusKey) Tasbih.dec()
                        bubble?.pulse()
                    }
                }
                heldCode = -1
            }
            return true
        }

        if (!Tasbih.active) return false

        // بعض الشاشات بتبعت "تقديم/ترجيع" للضغطة المطولة: نبعتها سكيب/رجوع للتطبيق التاني
        if (source == "ميديا" && isMediaPair(code) && code != Tasbih.plusKey && code != Tasbih.minusKey) {
            if (down && repeat == 0) sendOriginal(code)
            return true
        }

        if (code != Tasbih.plusKey && code != Tasbih.minusKey) return false

        if (down) {
            if (repeat == 0) {
                heldCode = code
                heldSource = source
                downTime = time
                longFired = false
                consumed += code
                main.removeCallbacks(longPress)
                main.postDelayed(longPress, LONG_MS)
            }
            return true
        }
        return false
    }

    /** نبعت الزرار الأصلي للتطبيق اللي شغال (سكيب أو رجوع). */
    private fun sendOriginal(code: Int) {
        val m = media
        if (m != null && m.running) { m.forward(code); return }
        val t = SystemClock.uptimeMillis()
        try {
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t + 20, KeyEvent.ACTION_UP, code, 0))
        } catch (ex: Exception) {}
    }

    private fun refreshBubble() {
        if (!::wm.isInitialized) return
        if (!Tasbih.showBubble || !android.provider.Settings.canDrawOverlays(ctx)) { removeBubble(); return }
        val b = bubble
        if (b != null) { b.invalidate(); return }
        val m = ctx.resources.displayMetrics
        val size = (minOf(m.widthPixels, m.heightPixels) * 0.24f).toInt()
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (Tasbih.bubbleX >= 0) Tasbih.bubbleX else m.widthPixels - size - size / 6
            y = if (Tasbih.bubbleY >= 0) Tasbih.bubbleY else size / 6
        }
        val v = BubbleView(ctx,
            onMove = { dx, dy ->
                params.x = (params.x + dx).coerceIn(0, m.widthPixels - size)
                params.y = (params.y + dy).coerceIn(0, m.heightPixels - size)
                try { wm.updateViewLayout(bubble, params) } catch (ex: Exception) {}
            },
            onMoveEnd = { Tasbih.bubbleX = params.x; Tasbih.bubbleY = params.y },
        )
        try {
            wm.addView(v, params)
            bubble = v; lp = params
        } catch (ex: Exception) {}
    }

    private fun removeBubble() {
        bubble?.let { try { wm.removeView(it) } catch (ex: Exception) {} }
        bubble = null
    }

    fun stop() {
        Tasbih.removeListener(onChange)
        media?.stop()
        Tasbih.serviceOn = false
        removeBubble()
    }

    companion object {
        const val LONG_MS = 450L
    }
}
