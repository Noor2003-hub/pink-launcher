package com.noor.pinklauncher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.content.Intent
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * بيشغّل دعاء الركوب وبعده أدعية الطريق (ملف واحد في res/raw).
 * لما يخلص، أو لما تدوسي "تم"، بينادي onDone عشان نفتح ZLink لو الموبايل متوصل.
 */
object DuaPlayer {
    /** الأدعية بدأت ولسه مخلصتش (حتى لو واقفة مؤقتًا). */
    var playing by mutableStateOf(false)
        private set

    /** واقفة مؤقتًا. */
    var paused by mutableStateOf(false)
        private set

    /** مكان القراءة دلوقتي بالمللي ثانية، أو -1 لو مفيش قراءة. */
    fun positionMs(): Int = try { if (playing) mp?.currentPosition ?: -1 else -1 } catch (e: Exception) { -1 }

    fun pause() {
        if (!playing || paused) return
        try { mp?.pause(); paused = true; setState() } catch (e: Exception) {}
    }

    fun resume() {
        if (!playing || !paused) return
        try { mp?.start(); paused = false; setState() } catch (e: Exception) {}
    }

    fun toggle() { if (paused) resume() else pause() }

    // زرار الإيقاف في الدركسيون: الشاشة بتبعته للمشغّل اللي شغال، فبنعمل جلسة ميديا طول ما الأذكار شغالة
    private var session: MediaSession? = null

    private fun setState() {
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(if (paused) PlaybackState.STATE_PAUSED else PlaybackState.STATE_PLAYING, (mp?.currentPosition ?: 0).toLong(), 1f)
                .build()
        )
    }

    private fun openSession(ctx: Context) {
        val s = MediaSession(ctx, "duas")
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(i: Intent): Boolean {
                @Suppress("DEPRECATION")
                val e = i.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount != 0) return true
                when (e.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> toggle()
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> pause()
                    KeyEvent.KEYCODE_MEDIA_PLAY -> resume()
                    else -> return false
                }
                DiagLog.add("الأذكار: زرار ${KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_")}")
                return true
            }
            override fun onPlay() = resume()
            override fun onPause() = pause()
        })
        s.isActive = true
        session = s
        setState()
    }

    /** بيتنادي مرة واحدة لما الأدعية تخلص أو تتقفل بزرار "تم". */
    var onDone: (() -> Unit)? = null

    private var mp: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var audio: AudioManager? = null

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun play(ctx: Context) {
        release()
        val app = ctx.applicationContext
        try {
            val afd = app.resources.openRawResourceFd(R.raw.dua_start)
            val player = MediaPlayer()
            player.setAudioAttributes(attrs)
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player.setOnCompletionListener { finish() }
            player.setOnErrorListener { _, _, _ -> finish(); true }
            player.prepare()

            // بنطلب الصوت، وبنتجاهل أي حد يحاول ياخده عشان الدعاء ميتقطعش من ناحيتنا
            audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
            val r = try { audio?.requestAudioFocus(focus!!) } catch (e: Exception) { -1 }
            DiagLog.add("الأذكار: طلب الصوت = ${if (r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) "اتوافق" else "اترفض ($r)"}، مستوى الصوت ${audio?.getStreamVolume(AudioManager.STREAM_MUSIC)}/${audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}")

            player.start()
            mp = player
            try { openSession(app) } catch (e: Exception) {}
            paused = false
            playing = true
        } catch (e: Exception) {
            DiagLog.add("الأذكار: خطأ ${e.javaClass.simpleName}: ${e.message}")
            release()
            playing = false
            paused = false
        }
    }

    /** وقف الأدعية واعتبريها اتقالت. */
    fun finish() {
        val wasPlaying = playing
        release()
        playing = false
        paused = false
        if (wasPlaying) onDone?.invoke()
    }

    private fun release() {
        try { session?.isActive = false; session?.release() } catch (e: Exception) {}
        session = null
        try { mp?.stop() } catch (e: Exception) {}
        try { mp?.release() } catch (e: Exception) {}
        mp = null
        try { focus?.let { audio?.abandonAudioFocusRequest(it) } } catch (e: Exception) {}
        focus = null
    }
}
