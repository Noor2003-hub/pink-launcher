package com.noor.tasbih

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * الدايرة المزخرفة اللي فيها الرقم.
 * دوسة: تشغيل/إيقاف وضع التسبيح. ضغطة مطولة: تصفير. سحب: تغيير المكان.
 */
@SuppressLint("ViewConstructor")
class BubbleView(ctx: Context, private val onMove: (dx: Int, dy: Int) -> Unit, private val onMoveEnd: () -> Unit) : View(ctx) {

    private val on: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.rosette_on)
    private val off: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.rosette_off)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.TRANSPARENT }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = resources.getFont(R.font.alex_ar_600)
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = resources.getFont(R.font.alex_ar_400)
        color = Color.parseColor("#6E5260")
    }
    private val dst = RectF()
    private val bounds = Rect()

    private var flash = false
    private val main = Handler(Looper.getMainLooper())

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        shadow.setShadowLayer(14f, 0f, 6f, Color.argb(90, 60, 20, 40))
        shadow.color = Color.argb(1, 0, 0, 0)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val pad = w * 0.06f
        dst.set(pad, pad, w - pad, h - pad)
        // ظل خفيف ورا الدايرة
        c.drawCircle(w / 2, h / 2, (w / 2 - pad) * 0.72f, shadow)
        val active = Tasbih.active
        c.drawBitmap(if (active) on else off, null, dst, bmpPaint)

        val n = Tasbih.count
        val s = arabicDigits(n)
        val d = dst.width()
        text.textSize = d * when (s.length) { 1, 2 -> 0.25f; 3 -> 0.20f; else -> 0.16f }
        text.color = if (flash) Color.parseColor("#E08AA8") else if (active) Color.parseColor("#B13E66") else Color.parseColor("#8C7C84")
        text.getTextBounds(s, 0, s.length, bounds)
        val cy = h / 2 + (if (active) 0f else -d * 0.03f)
        c.drawText(s, w / 2, cy - bounds.exactCenterY(), text)
        if (!active) {
            small.textSize = d * 0.07f
            c.drawText("متوقف", w / 2, cy + d * 0.15f, small)
        }
    }

    fun pulse() {
        flash = true; invalidate()
        main.postDelayed({ flash = false; invalidate() }, 160)
    }

    // اللمس: دوسة / ضغطة مطولة / سحب
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f; private var downY = 0f
    private var lastX = 0f; private var lastY = 0f
    private var dragging = false
    private var longDone = false
    private val longPress = Runnable {
        longDone = true
        Tasbih.reset()
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        pulse()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY; lastX = downX; lastY = downY
                dragging = false; longDone = false
                main.postDelayed(longPress, 700)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && (abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop)) {
                    dragging = true
                    main.removeCallbacks(longPress)
                }
                if (dragging) {
                    onMove((e.rawX - lastX).toInt(), (e.rawY - lastY).toInt())
                    lastX = e.rawX; lastY = e.rawY
                }
            }
            MotionEvent.ACTION_UP -> {
                main.removeCallbacks(longPress)
                if (dragging) onMoveEnd()
                else if (!longDone) Tasbih.active = !Tasbih.active
            }
            MotionEvent.ACTION_CANCEL -> main.removeCallbacks(longPress)
        }
        return true
    }
}
