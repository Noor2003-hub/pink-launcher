package com.noor.tasbih

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** شاشة الإعدادات: تفعيل الخدمة، العداد، اختيار الزراير، واختبار زراير الدركسيون. */
class MainActivity : Activity() {

    private val bg = Color.parseColor("#F8E9EF")
    private val ink = Color.parseColor("#3A2530")
    private val muted = Color.parseColor("#6E5260")
    private val accent = Color.parseColor("#B13E66")
    private val card = Color.parseColor("#FFF8FB")

    private lateinit var regular: Typeface
    private lateinit var bold: Typeface

    private lateinit var status: TextView
    private lateinit var setupBox: LinearLayout
    private lateinit var bubble: BubbleView
    private lateinit var plusLabel: TextView
    private lateinit var minusLabel: TextView
    private lateinit var learnHint: TextView
    private lateinit var bubbleBtn: Button
    private lateinit var activeBtn: Button
    private lateinit var keysLog: TextView
    private lateinit var mediaBtn: Button
    private lateinit var notifNote: TextView

    private val onChange: () -> Unit = { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tasbih.init(this)
        Probe.startBroadcasts(this)
        regular = resources.getFont(R.font.alex_ar_400)
        bold = resources.getFont(R.font.alex_ar_600)
        window.statusBarColor = bg

        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(24), dp(20), dp(24), dp(28))
        }

        root.addView(text("عداد التسبيح", 28f, bold, ink))

        // تفعيل الخدمة
        val c1 = cardBox(dp(16))
        status = text("", 18f, bold, accent)
        c1.addView(status)
        setupBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupBox.addView(text(
            "عشان العداد يقرأ زراير الدركسيون ويظهر فوق التطبيقات، لازم تفعّليه مرة واحدة:\n" +
                "١. دوسي \"فتح الإعدادات\" واختاري \"عداد التسبيح\" وفعّليه.\n" +
                "٢. لو الاختيار رمادي أو قالك \"إعداد مقيّد\": دوسي \"معلومات التطبيق\"، ومن النقط التلاتة فوق اختاري \"السماح بالإعدادات المقيّدة\"، وبعدين ارجعي للخطوة ١.",
            16f, regular, muted).apply { setLineSpacing(0f, 1.35f); setPadding(0, dp(8), 0, dp(8)) })
        val row1 = row(dp(10))
        row1.addView(button("فتح الإعدادات", true) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, weightLp())
        row1.addView(button("معلومات التطبيق", false) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }, weightLp())
        setupBox.addView(row1)
        c1.addView(setupBox)
        root.addView(c1, cardLp(dp(16)))

        // العداد
        val c2 = cardBox(dp(16))
        val counterRow = row(dp(20))
        bubble = BubbleView(this, onMove = { _, _ -> }, onMoveEnd = {})
        counterRow.addView(bubble, LinearLayout.LayoutParams(dp(170), dp(170)))
        val btns = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val pm = row(dp(10))
        pm.addView(button("+١", true) { Tasbih.inc(); bubble.pulse() }, weightLp())
        pm.addView(button("−١", false) { Tasbih.dec() }, weightLp())
        btns.addView(pm)
        btns.addView(button("تصفير", false) { Tasbih.reset() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        btns.addView(text("دوسة على الدايرة توقفها أو تشغلها، وضغطة مطولة عليها تصفّرها.", 14f, regular, muted).apply { setPadding(0, dp(10), 0, 0) })
        counterRow.addView(btns, weightLp())
        c2.addView(counterRow)
        root.addView(c2, cardLp(dp(16)))

        // الزراير
        val c3 = cardBox(dp(16))
        c3.addView(text("زراير التسبيح", 20f, bold, ink))
        c3.addView(text("ضغطة سريعة = تسبيحة. ضغطة مطولة = الزرار بيشتغل عادي (سكيب أو رجوع).", 14f, regular, muted).apply { setPadding(0, dp(4), 0, dp(8)) })
        val r2 = row(dp(10)); plusLabel = text("", 17f, regular, ink)
        r2.addView(plusLabel, weightLp()); r2.addView(button("تغيير", false) { Tasbih.learning = "plus" })
        c3.addView(r2)
        val r3 = row(dp(10)); minusLabel = text("", 17f, regular, ink)
        r3.addView(minusLabel, weightLp()); r3.addView(button("تغيير", false) { Tasbih.learning = "minus" })
        c3.addView(r3, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        learnHint = text("", 16f, bold, accent).apply { setPadding(0, dp(10), 0, 0) }
        c3.addView(learnHint)
        notifNote = text("", 14f, regular, muted).apply { setPadding(0, dp(12), 0, dp(8)); setLineSpacing(0f, 1.3f) }
        c3.addView(notifNote)
        mediaBtn = button("السماح بالضغطة المطولة", true) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        c3.addView(mediaBtn)
        root.addView(c3, cardLp(dp(16)))

        // تشغيل وإخفاء
        val r4 = row(dp(10))
        bubbleBtn = button("", false) { Tasbih.showBubble = !Tasbih.showBubble }
        activeBtn = button("", false) { Tasbih.active = !Tasbih.active }
        r4.addView(bubbleBtn, weightLp()); r4.addView(activeBtn, weightLp())
        root.addView(r4, cardLp(dp(16)))

        // اختبار زراير الدركسيون
        val c5 = cardBox(dp(16))
        c5.addView(text("اختبار زراير الدركسيون", 20f, bold, ink))
        c5.addView(text("دوسي على أي زرار في الدركسيون، ولو وصل هيظهر اسمه هنا:", 14f, regular, muted).apply { setPadding(0, dp(4), 0, dp(8)) })
        val r5 = row(dp(10))
        r5.addView(button("مسح", false) { Tasbih.recentKeys.clear(); refresh() })
        c5.addView(r5)
        keysLog = text("", 16f, regular, ink).apply { setLineSpacing(0f, 1.3f) }
        c5.addView(keysLog)
        root.addView(c5, cardLp(dp(16)))

        val scroll = ScrollView(this).apply { setBackgroundColor(bg); addView(root) }
        setContentView(scroll)
        refresh()
    }

    override fun onResume() { super.onResume(); Tasbih.addListener(onChange); refresh() }
    override fun onPause() { Tasbih.removeListener(onChange); Tasbih.learning = null; super.onPause() }

    private fun serviceEnabled(): Boolean {
        if (Tasbih.serviceOn) return true
        val list = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = "$packageName/${TasbihService::class.java.name}"
        val sp = TextUtils.SimpleStringSplitter(':'); sp.setString(list)
        while (sp.hasNext()) if (sp.next().equals(me, ignoreCase = true)) return true
        return false
    }

    private fun refresh() {
        val on = serviceEnabled()
        status.text = if (on) "شغّال ✓  العداد بيقرأ زراير الدركسيون" else "لسه مش متفعّل"
        setupBox.visibility = if (on) View.GONE else View.VISIBLE
        bubble.invalidate()
        plusLabel.text = "زيادة:  ${Tasbih.keyName(Tasbih.plusKey)}"
        minusLabel.text = "نقصان:  ${Tasbih.keyName(Tasbih.minusKey)}"
        learnHint.text = when (Tasbih.learning) {
            "plus" -> "دوسي دلوقتي على زرار الدركسيون اللي عاوزاه للزيادة…"
            "minus" -> "دوسي دلوقتي على زرار الدركسيون اللي عاوزاه للنقصان…"
            else -> ""
        }
        learnHint.visibility = if (Tasbih.learning == null) View.GONE else View.VISIBLE
        bubbleBtn.text = if (Tasbih.showBubble) "الدايرة: ظاهرة" else "الدايرة: مخفية"
        val notifOk = (Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: "").contains(packageName)
        notifNote.text = if (notifOk) "الضغطة المطولة بتبعت سكيب/رجوع لليوتيوب أو CarPlay ✓"
            else "عشان الضغطة المطولة تعمل سكيب أو رجوع في اليوتيوب أو CarPlay، اسمحي للعداد مرة واحدة من الزرار ده واختاري \"عداد التسبيح\". (من غير الإذن ده ممكن تشتغل برضو، بس مش مضمونة.)"
        mediaBtn.visibility = if (notifOk) View.GONE else View.VISIBLE
        activeBtn.text = if (Tasbih.active) "التسبيح: شغّال" else "التسبيح: متوقف"
        keysLog.text = if (Tasbih.recentKeys.isEmpty()) (if (on) "لسه مفيش زراير وصلت" else "العداد مش متفعّل، بس اختبار وضع الميديا شغال")
        else Tasbih.recentKeys.joinToString("\n")
    }

    // ---- أدوات بناء الشاشة ----
    private fun text(s: String, size: Float, tf: Typeface, color: Int) = TextView(this).apply {
        text = s; textSize = size; typeface = tf; setTextColor(color); gravity = Gravity.START
        textDirection = View.TEXT_DIRECTION_RTL
    }

    private fun cardBox(pad: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(pad, pad, pad, pad)
        background = GradientDrawable().apply { setColor(card); cornerRadius = pad * 1.4f; setStroke(2, Color.parseColor("#F0D4DF")) }
    }

    private fun row(gap: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        dividerDrawable = GradientDrawable().apply { setSize(gap, gap); setColor(Color.TRANSPARENT) }
    }

    private fun button(label: String, primary: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 17f; typeface = bold
        setTextColor(if (primary) Color.WHITE else accent)
        stateListAnimator = null
        minHeight = (56 * resources.displayMetrics.density).toInt()
        setPadding((18 * resources.displayMetrics.density).toInt(), 0, (18 * resources.displayMetrics.density).toInt(), 0)
        background = GradientDrawable().apply {
            cornerRadius = 100f
            if (primary) setColor(accent) else { setColor(Color.WHITE); setStroke(3, Color.parseColor("#E3B9C9")) }
        }
        setOnClickListener { onClick() }
    }

    private fun weightLp() = LinearLayout.LayoutParams(0, -2, 1f)
    private fun cardLp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top }

    @Suppress("unused")
    private fun frame() = FrameLayout(this)
}
