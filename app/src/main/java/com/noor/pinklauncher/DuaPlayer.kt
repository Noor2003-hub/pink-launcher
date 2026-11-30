package com.noor.pinklauncher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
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
        try { mp?.pause(); paused = true } catch (e: Exception) {}
    }

    fun resume() {
        if (!playing || !paused) return
        try { mp?.start(); paused = false } catch (e: Exception) {}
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
        try { mp?.stop() } catch (e: Exception) {}
        try { mp?.release() } catch (e: Exception) {}
        mp = null
        try { focus?.let { audio?.abandonAudioFocusRequest(it) } } catch (e: Exception) {}
        focus = null
    }
}
