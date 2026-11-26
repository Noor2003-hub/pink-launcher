package com.noor.tasbih

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * بتقرأ زراير الدركسيون حتى والتطبيق مقفول:
 * ضغطة سريعة على زرار الزيادة/النقصان = تسبيحة، ضغطة مطولة = شغل الزرار الأصلي.
 * وبتعرض الدايرة فوق أي حاجة على الشاشة.
 */
class TasbihService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var audio: AudioManager
    private var bubble: BubbleView? = null
    private var lp: WindowManager.LayoutParams? = null

    // الزرار اللي متداس دلوقتي
    private var heldCode = -1
    private var longFired = false
    private val consumed = mutableSetOf<Int>()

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

    private val onChange: () -> Unit = { refreshBubble() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Tasbih.init(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        Tasbih.serviceOn = true
        Probe.startBroadcasts(this)
        Tasbih.log("الخدمة اشتغلت")
        Tasbih.addListener(onChange)
        refreshBubble()
    }

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val code = e.keyCode
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) Tasbih.logKey(code)

        // وضع "تعلّم الزرار"
        val learn = Tasbih.learning
        if (learn != null && e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            if (learn == "plus") Tasbih.plusKey = code else Tasbih.minusKey = code
            Tasbih.learning = null
            consumed += code
            return true
        }

        // أي UP لزرار احنا أخدنا الـ DOWN بتاعه لازم ناخده هو كمان
        if (e.action == KeyEvent.ACTION_UP && consumed.remove(code)) {
            if (code == heldCode) {
                main.removeCallbacks(longPress)
                main.removeCallbacks(volumeRepeat)
                if (!longFired) {
                    if (code == Tasbih.plusKey) Tasbih.inc() else if (code == Tasbih.minusKey) Tasbih.dec()
                    bubble?.pulse()
                }
                heldCode = -1
            }
            return true
        }

        if (code != Tasbih.plusKey && code != Tasbih.minusKey) return false
        if (!Tasbih.active) return false

        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) {
                heldCode = code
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
        val t = SystemClock.uptimeMillis()
        try {
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t + 20, KeyEvent.ACTION_UP, code, 0))
        } catch (ex: Exception) {}
    }

    private fun refreshBubble() {
        if (!::wm.isInitialized) return
        if (!Tasbih.showBubble) { removeBubble(); return }
        val b = bubble
        if (b != null) { b.invalidate(); return }
        val m = resources.displayMetrics
        val size = (minOf(m.widthPixels, m.heightPixels) * 0.24f).toInt()
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (Tasbih.bubbleX >= 0) Tasbih.bubbleX else m.widthPixels - size - size / 6
            y = if (Tasbih.bubbleY >= 0) Tasbih.bubbleY else size / 6
        }
        val v = BubbleView(this,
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        Tasbih.removeListener(onChange)
        Tasbih.serviceOn = false
        removeBubble()
        super.onDestroy()
    }

    companion object {
        const val LONG_MS = 450L
    }
}
