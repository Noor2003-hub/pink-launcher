package com.noor.tasbih

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

/**
 * شاشة العربية بتبعت زراير الدركسيون (التالي/السابق) لمشغّل الصوت اللي شغال.
 * عشان كده، طول ما التسبيح شغال، التطبيق بيعمل نفسه مشغّل صوت (صامت تمامًا)
 * فالزراير توصله هو. ولما تقفلي التسبيح من الدايرة، الزراير بترجع لليوتيوب/CarPlay عادي.
 */
class MediaKeys(
    private val ctx: Context,
    private val onKey: (code: Int, down: Boolean, repeat: Int, time: Long) -> Boolean,
) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var session: MediaSession? = null
    private var track: AudioTrack? = null
    private var lastRestart = 0L
    private var lastCount = 0
    var running = false
        private set

    fun start() {
        if (running) return
        val s = MediaSession(ctx, "tasbih")
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(i: Intent): Boolean {
                @Suppress("DEPRECATION")
                val e = i.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                val used = onKey(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.repeatCount, e.eventTime)
                // زرار مش بتاعنا (زي الإيقاف): نبعته للتطبيق اللي شغال
                if (!used && e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) forward(e.keyCode)
                return true
            }
            // بعض الشاشات بتنادي دول مباشرة بدل ما تبعت الزرار
            override fun onPlay() { forward(KeyEvent.KEYCODE_MEDIA_PLAY) }
            override fun onPause() { forward(KeyEvent.KEYCODE_MEDIA_PAUSE) }
            override fun onSkipToNext() = tap(KeyEvent.KEYCODE_MEDIA_NEXT)
            override fun onSkipToPrevious() = tap(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            override fun onFastForward() = tap(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
            override fun onRewind() = tap(KeyEvent.KEYCODE_MEDIA_REWIND)
        })
        s.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "عداد التسبيح").build())
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_REWIND
                )
                .setState(PlaybackState.STATE_PLAYING, 0, 1f)
                .build()
        )
        s.isActive = true
        session = s
        startSilence()
        audio.registerAudioPlaybackCallback(playbackCb, main)
        running = true
    }

    fun stop() {
        if (!running) return
        running = false
        try { audio.unregisterAudioPlaybackCallback(playbackCb) } catch (e: Exception) {}
        try { track?.stop(); track?.release() } catch (e: Exception) {}
        track = null
        session?.let { it.isActive = false; it.release() }
        session = null
    }

    private fun tap(code: Int) {
        val t = SystemClock.uptimeMillis()
        if (!onKey(code, true, 0, t)) { forward(code); return }
        onKey(code, false, 0, t)
    }

    // صوت صامت شغال على طول (من غير ما ياخد الصوت من حد)، عشان النظام يعتبرنا المشغّل الحالي
    private fun startSilence() {
        try {
            val rate = 8000
            val frames = rate // ثانية صمت بتتكرر
            val buf = ShortArray(frames)
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(frames * 2)
                .build()
            t.write(buf, 0, buf.size)
            t.setLoopPoints(0, frames, -1)
            t.setVolume(0f)
            t.play()
            track = t
        } catch (e: Exception) {}
    }

    // لما تطبيق تاني يبدأ يشغّل صوت (يوتيوب، CarPlay...) بنرجع نبقى آخر واحد شغّال، عشان الزراير تفضل عندنا
    private val playbackCb = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            // عدد المشغّلات زاد = تطبيق تاني بدأ يشغّل صوت
            val n = configs.size
            val grew = n > lastCount
            lastCount = n
            if (!grew || track == null) return
            main.removeCallbacks(reassert)
            main.postDelayed(reassert, 700)
        }
    }

    private val reassert = Runnable {
        val now = SystemClock.elapsedRealtime()
        if (!running || now - lastRestart < 3000) return@Runnable
        lastRestart = now
        try {
            track?.pause(); track?.flush()
            track?.reloadStaticData()
            track?.setLoopPoints(0, 8000, -1)
            track?.play()
        } catch (e: Exception) {}
        session?.isActive = true
    }

    /** الضغطة المطولة: نبعت الزرار للتطبيق التاني (سكيب أو رجوع). */
    fun forward(code: Int) {
        // الأفضل: نكلم التطبيق التاني مباشرة (محتاج إذن "الوصول للإشعارات")
        try {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val list = msm.getActiveSessions(ComponentName(ctx, TasbihNotifListener::class.java))
                .filter { it.packageName != ctx.packageName }
            val target: MediaController? = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
            if (target != null) {
                when (code) {
                    KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> target.transportControls.skipToNext()
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_REWIND -> target.transportControls.skipToPrevious()
                    else -> {
                        val t = SystemClock.uptimeMillis()
                        target.dispatchMediaButtonEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
                        target.dispatchMediaButtonEvent(KeyEvent(t, t + 20, KeyEvent.ACTION_UP, code, 0))
                    }
                }
                Tasbih.log("اتبعت لـ ${target.packageName.substringAfterLast('.')}")
                return
            }
        } catch (e: SecurityException) {
            // مفيش إذن: نجرب الطريقة التانية
        } catch (e: Exception) {}

        // من غير إذن: نتنحى لحظة ونبعت الزرار للنظام
        val s = session ?: return
        s.isActive = false
        val t = SystemClock.uptimeMillis()
        val c = when (code) {
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> KeyEvent.KEYCODE_MEDIA_NEXT
            KeyEvent.KEYCODE_MEDIA_REWIND -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> code
        }
        try {
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, c, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t + 20, KeyEvent.ACTION_UP, c, 0))
        } catch (e: Exception) {}
        main.postDelayed({ if (running) session?.isActive = true }, 600)
    }
}
