package com.noor.tasbih

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.view.KeyEvent

/**
 * اختبارات إضافية لزراير الدركسيون، لأن شاشات كتير بتبعت الزراير بطرق خاصة بيها:
 * ١. إشارات (broadcasts) معروفة من شاشات العربيات الصيني.
 * ٢. وضع الميديا: التطبيق يعمل نفسه مشغّل صوت عشان زراير التالي/السابق توصله.
 */
object Probe {
    // إشارات معروفة بتبعتها شاشات العربيات لما تدوسي زراير الدركسيون
    private val ACTIONS = listOf(
        Intent.ACTION_MEDIA_BUTTON,
        "com.android.music.musicservicecommand",
        "com.android.music.musicservicecommand.next",
        "com.android.music.musicservicecommand.previous",
        "com.android.music.musicservicecommand.togglepause",
        "com.microntek.irkeyDown",
        "com.microntek.irkeyUp",
        "com.microntek.app",
        "com.syu.keyevent",
        "com.syu.ms.key",
        "com.fyt.key",
        "com.ts.key",
        "com.ts.keyevent",
        "android.intent.action.KEY_EVENT",
        "android.intent.action.STEERING_WHEEL",
        "com.car.key",
        "com.zjinnova.zlink.key",
        "com.zlink.key",
        "com.hzbhd.keyevent",
        "com.autochips.keyevent",
        "com.xy.keyevent",
        "com.nwd.action.ACTION_KEY_VALUE",
        "com.yf.key",
        "com.carmedia.key",
    )

    private var receiver: BroadcastReceiver? = null

    fun startBroadcasts(ctx: Context) {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { logIntent("إشارة", i) }
        }
        val f = IntentFilter().apply { ACTIONS.forEach { addAction(it) }; priority = 999 }
        if (Build.VERSION.SDK_INT >= 33) ctx.applicationContext.registerReceiver(r, f, Context.RECEIVER_EXPORTED)
        else ctx.applicationContext.registerReceiver(r, f)
        receiver = r
    }

    fun logIntent(source: String, i: Intent) {
        val key = try {
            @Suppress("DEPRECATION")
            i.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
        } catch (e: Exception) { null }
        if (key != null) {
            if (key.action == KeyEvent.ACTION_DOWN) Tasbih.logKey(key.keyCode, source)
            return
        }
        val extras = try {
            i.extras?.keySet()?.joinToString(" ") { k -> "$k=${i.extras?.get(k)}" } ?: ""
        } catch (e: Exception) { "" }
        Tasbih.log("$source: ${i.action?.substringAfterLast('.')} $extras".take(120))
    }

    // ---- وضع الميديا ----
    private var session: MediaSession? = null
    private var track: AudioTrack? = null
    var mediaOn = false
        private set

    fun startMedia(ctx: Context) {
        if (session != null) return
        val s = MediaSession(ctx.applicationContext, "tasbih")
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(i: Intent): Boolean {
                logIntent("ميديا", i)
                return true
            }
            override fun onSkipToNext() { Tasbih.log("ميديا: التالي") }
            override fun onSkipToPrevious() { Tasbih.log("ميديا: السابق") }
            override fun onPlay() { Tasbih.log("ميديا: تشغيل") }
            override fun onPause() { Tasbih.log("ميديا: إيقاف") }
        })
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(PlaybackState.STATE_PLAYING, 0, 1f)
                .build()
        )
        s.isActive = true
        session = s
        // صوت صامت قصير عشان النظام يعتبرنا آخر حد شغّل صوت
        try {
            val rate = 8000
            val buf = ShortArray(rate / 2)
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(buf.size * 2)
                .build()
            t.write(buf, 0, buf.size)
            t.play()
            track = t
        } catch (e: Exception) {}
        mediaOn = true
        Tasbih.log("وضع الميديا اشتغل: دوسي التالي/السابق")
    }

    fun stopMedia() {
        try { track?.release() } catch (e: Exception) {}
        track = null
        session?.let { it.isActive = false; it.release() }
        session = null
        if (mediaOn) Tasbih.log("وضع الميديا اتقفل")
        mediaOn = false
    }
}

/** بيستقبل زرار الميديا لو الشاشة بتبعته لكل التطبيقات (شاشات قديمة). */
class MediaButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Tasbih.init(context)
        Probe.logIntent("زرار ميديا", intent)
    }
}
