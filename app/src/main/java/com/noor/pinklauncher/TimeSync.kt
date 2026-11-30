package com.noor.pinklauncher

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * ساعة الشاشة بتقدّم مع الوقت، فبنحسب الوقت الصح بنفسنا:
 * من الإنترنت (سيرفرات الوقت) ومن الـ GPS (الأقمار الصناعية فيها ساعات دقيقة جدًا)،
 * وبنعرضه دايمًا بتوقيت الكويت، مهما كانت ساعة الشاشة غلط.
 */
object TimeSync {
    val KW: TimeZone = TimeZone.getTimeZone("Asia/Kuwait")

    /** الفرق بين الوقت الصح وساعة الشاشة (بالمللي ثانية). */
    @Volatile private var offset = 0L
    @Volatile private var lastSyncElapsed = 0L
    @Volatile private var lastGpsElapsed = 0L
    private var prefs: android.content.SharedPreferences? = null
    @Volatile var loopStarted = false

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.applicationContext.getSharedPreferences("time", Context.MODE_PRIVATE)
        offset = prefs!!.getLong("offset", 0L)
    }

    /** الوقت الصح دلوقتي. */
    fun now(): Long = System.currentTimeMillis() + offset

    /** تقويم بتوقيت الكويت على الوقت الصح. */
    fun calendar(): Calendar = Calendar.getInstance(KW, Locale("ar")).apply { timeInMillis = now() }

    private fun setTrue(trueNow: Long) {
        offset = trueNow - System.currentTimeMillis()
        lastSyncElapsed = SystemClock.elapsedRealtime()
        prefs?.edit()?.putLong("offset", offset)?.apply()
    }

    /** وقت الـ GPS: دقيق جدًا ومش محتاج نت. بناخده مرة كل دقيقة بالكتير. */
    fun fromGps(l: Location) {
        if (l.provider != LocationManager.GPS_PROVIDER || l.time <= 0) return
        val nowEl = SystemClock.elapsedRealtime()
        if (nowEl - lastGpsElapsed < 60_000L) return
        val age = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000L
        if (age < 0 || age > 5_000) return
        val t = l.time + age
        // بعض الشاشات بتحط ساعتها هي مكان وقت الـ GPS: نتجاهله لو طلع نفس ساعة الشاشة بالظبط
        if (kotlin.math.abs(t - System.currentTimeMillis()) < 500) return
        lastGpsElapsed = nowEl
        setTrue(t)
    }

    /** من الإنترنت. بيرجع true لو نجح. (بيتنادي من خيط في الخلفية) */
    fun syncNetwork(): Boolean = sntp("time.google.com") || sntp("pool.ntp.org") || httpDate()

    // بروتوكول الوقت (NTP): دقة في حدود أجزاء من الثانية
    private fun sntp(host: String): Boolean = try {
        DatagramSocket().use { s ->
            s.soTimeout = 4000
            val buf = ByteArray(48)
            buf[0] = 0x1B // نسخة 3، وضع عميل
            val addr = InetAddress.getByName(host)
            val t0 = SystemClock.elapsedRealtime()
            s.send(DatagramPacket(buf, buf.size, addr, 123))
            val resp = DatagramPacket(buf, buf.size)
            s.receive(resp)
            val t1 = SystemClock.elapsedRealtime()
            fun ts(o: Int): Long {
                var sec = 0L; var frac = 0L
                for (i in 0..3) sec = (sec shl 8) or (buf[o + i].toLong() and 0xFF)
                for (i in 4..7) frac = (frac shl 8) or (buf[o + i].toLong() and 0xFF)
                return (sec - 2208988800L) * 1000L + (frac * 1000L shr 32)
            }
            val serverTx = ts(40)
            if (serverTx < 1_700_000_000_000L) false
            else {
                val trueAtT1 = serverTx + (t1 - t0) / 2
                setTrue(trueAtT1 + (SystemClock.elapsedRealtime() - t1))
                true
            }
        }
    } catch (e: Exception) { false }

    // احتياطي: تاريخ السيرفر في رد صفحة ويب (دقة ثانية)
    private fun httpDate(): Boolean = try {
        val c = URL("https://www.google.com/generate_204").openConnection() as HttpURLConnection
        c.connectTimeout = 5000; c.readTimeout = 5000
        val t0 = SystemClock.elapsedRealtime()
        c.connect()
        val date = c.date
        val t1 = SystemClock.elapsedRealtime()
        c.disconnect()
        if (date < 1_700_000_000_000L) false
        else { setTrue(date + 500 + (t1 - t0) / 2); true }
    } catch (e: Exception) { false }

    /** آخر مرة اتظبط فيها الوقت من قد إيه (بالدقايق)، أو -1 لو لسه. */
    fun minutesSinceSync(): Long =
        if (lastSyncElapsed == 0L) -1 else (SystemClock.elapsedRealtime() - lastSyncElapsed) / 60_000L
}
