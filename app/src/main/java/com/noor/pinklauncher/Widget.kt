package com.noor.pinklauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ======================= بيانات المشوار =======================
data class TripInfo(val startMillis: Long = 0L, val distanceM: Float = 0f, val active: Boolean = false)

private fun arNum(s: String): String = s.map {
    when (it) {
        in '0'..'9' -> "٠١٢٣٤٥٦٧٨٩"[it - '0']
        '.' -> '٫'
        else -> it
    }
}.joinToString("")

// ======================= الموسيقى =======================
class MediaListener : NotificationListenerService()

data class MediaInfo(
    val title: String?,
    val artist: String?,
    val art: ImageBitmap?,
    val playing: Boolean,
    val controller: MediaController,
)

object MediaHelper {
    private var lastArtSource: Any? = null
    private var lastArt: ImageBitmap? = null

    fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun openSettings(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: Exception) {
            }
        }
    }

    fun current(ctx: Context): MediaInfo? {
        return try {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val list = msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java))
            val c = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
            if (c == null) return null
            val md = c.metadata
            val bmp = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val art = if (bmp != null && bmp === lastArtSource) {
                lastArt
            } else {
                val a = bmp?.asImageBitmap()
                lastArtSource = bmp
                lastArt = a
                a
            }
            MediaInfo(
                title = md?.getString(MediaMetadata.METADATA_KEY_TITLE),
                artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
                art = art,
                playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
                controller = c,
            )
        } catch (e: Exception) {
            null
        }
    }
}

// ======================= الصور =======================
object PhotoStore {
    private fun dir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }

    fun list(ctx: Context): List<File> =
        dir(ctx).listFiles()?.filter { it.extension == "jpg" }?.sortedBy { it.name } ?: emptyList()

    fun clear(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
    }

    // بننسخ الصور جوه التطبيق بحجم مناسب للشاشة، وبنلفّها صح لو متصورة بالطول
    fun import(ctx: Context, uris: List<Uri>) {
        for ((i, u) in uris.withIndex()) {
            try {
                val src = ImageDecoder.createSource(ctx.contentResolver, u)
                val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val scale = min(1f, 1600f / max(w, h).toFloat())
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val f = File(dir(ctx), "p_${System.currentTimeMillis()}_$i.jpg")
                FileOutputStream(f).use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
            } catch (e: Exception) {
            }
        }
    }

    fun load(f: File): ImageBitmap? = try {
        BitmapFactory.decodeFile(f.path)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

// ======================= الويدجت =======================
@Composable
fun MiddleWidget(loc: CarLocation?, trip: TripInfo, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("widget", Context.MODE_PRIVATE) }
    var mode by remember { mutableIntStateOf(prefs.getInt("mode", 0)) }
    var photos by remember { mutableStateOf(PhotoStore.list(ctx)) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                withContext(Dispatchers.IO) { PhotoStore.import(ctx, uris) }
                photos = PhotoStore.list(ctx)
            }
        }
    }
    val pickPhotos = {
        try {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
        }
    }

    Box(modifier.glass(p)) {
        if (mode == 0) {
            TripMusic(loc, trip, Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 84.dp, bottom = 128.dp))
        } else {
            PhotoFrame(photos, onAdd = pickPhotos, modifier = Modifier.fillMaxSize())
        }

        // الشريط اللي فوق: العنوان والتبديل
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mode == 0) {
                T("مشوارك", 18.sp, weight = 500, color = p.gold2)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallPill(Icons.Rounded.Add, "صور") { pickPhotos() }
                    if (photos.isNotEmpty()) {
                        SmallPill(Icons.Rounded.DeleteOutline, "مسح") {
                            PhotoStore.clear(ctx)
                            photos = emptyList()
                        }
                    }
                }
            }
            Row(
                Modifier.clip(RoundedCornerShape(24.dp)).background(p.soft).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModeButton(Icons.Outlined.DirectionsCar, "الرحلة والموسيقى", mode == 0) {
                    mode = 0; prefs.edit().putInt("mode", 0).apply()
                }
                ModeButton(Icons.Outlined.Image, "الصور", mode == 1) {
                    mode = 1; prefs.edit().putInt("mode", 1).apply()
                }
            }
        }

        PrayerPanel(loc, Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth())
    }
}

@Composable
private fun ModeButton(icon: ImageVector, desc: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier
            .width(56.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (on) p.accent else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = if (on) Color.White else p.muted, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SmallPill(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (p.dark) DarkPal.glass else LightPal.glass)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        T(label, 16.sp, weight = 500, color = p.accentText)
    }
}

// ---------------- الرحلة + الموسيقى ----------------
@Composable
private fun TripMusic(loc: CarLocation?, trip: TripInfo, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(5_000)
        }
    }
    val elapsed = if (trip.active) (now - trip.startMillis).coerceAtLeast(0) else 0L
    val mins = (elapsed / 60_000L).toInt()
    val duration = if (mins < 60) "${arNum(mins.toString())} د" else "${arNum((mins / 60).toString())} س ${arNum((mins % 60).toString())} د"
    val km = trip.distanceM / 1000f
    val distance = "${arNum(String.format(Locale.US, "%.1f", km))} كم"
    val hours = elapsed / 3_600_000.0
    val avg = if (hours > 0.01 && trip.distanceM > 50f) (km / hours).roundToInt() else 0
    val avgText = "${arNum(avg.toString())} كم/س"

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T("${loc?.kmh ?: 0}", 100.sp, weight = 200, tight = true, maxLines = 1, letterSpacing = (-3).sp)
                T("كم/س", 17.sp, color = p.muted)
            }
            Spacer(Modifier.width(22.dp))
            Box(Modifier.width(1.dp).height(120.dp).background(p.goldLine))
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatRow("المدة", duration)
                StatRow("المسافة", distance)
                StatRow("المتوسط", avgText)
            }
        }
        Spacer(Modifier.weight(1f))
        NowPlaying(Modifier.fillMaxWidth())
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        T(label, 17.sp, color = p.muted, maxLines = 1)
        T(value, 26.sp, weight = 400, maxLines = 1)
    }
}

@Composable
private fun NowPlaying(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(MediaHelper.hasAccess(ctx)) }
    var info by remember { mutableStateOf<MediaInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            granted = MediaHelper.hasAccess(ctx)
            info = if (granted) MediaHelper.current(ctx) else null
            delay(1000)
        }
    }

    Row(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(p.chip)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(p.soft),
            contentAlignment = Alignment.Center,
        ) {
            val art = info?.art
            if (art != null) {
                Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = p.accentText, modifier = Modifier.size(34.dp))
            }
        }

        if (!granted) {
            Column(Modifier.weight(1f)) {
                T("اعرضي اللي شغال دلوقتي", 18.sp, weight = 600, maxLines = 1)
                T("محتاجة إذن مرة واحدة", 15.sp, color = p.muted, maxLines = 1)
            }
            PinkButton(Modifier.height(56.dp), onClick = { MediaHelper.openSettings(ctx) }) {
                Spacer(Modifier.width(20.dp))
                T("فعّلي", 20.sp, weight = 600, color = Color.White)
                Spacer(Modifier.width(20.dp))
            }
            return@Row
        }

        Column(Modifier.weight(1f)) {
            T(info?.title ?: "مفيش حاجة شغالة", 20.sp, weight = 600, maxLines = 1)
            val artist = info?.artist
            if (!artist.isNullOrBlank()) T(artist, 16.sp, color = p.muted, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CtrlButton(Icons.Rounded.SkipPrevious, "السابق") { info?.controller?.transportControls?.skipToPrevious() }
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(p.btnTop, p.btnBottom)))
                    .clickable {
                        val c = info?.controller ?: return@clickable
                        if (info?.playing == true) c.transportControls.pause() else c.transportControls.play()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (info?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "تشغيل أو إيقاف",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
            CtrlButton(Icons.Rounded.SkipNext, "التالي") { info?.controller?.transportControls?.skipToNext() }
        }
    }
}

@Composable
private fun CtrlButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier.size(52.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = p.muted, modifier = Modifier.size(30.dp))
    }
}

// ---------------- برواز الصور ----------------
@Composable
private fun PhotoFrame(photos: List<File>, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    if (photos.isEmpty()) {
        Column(
            modifier.background(p.soft).padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = p.accentText, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(12.dp))
            T("ضيفي صورك هنا", 24.sp, weight = 500)
            Spacer(Modifier.height(16.dp))
            PinkButton(Modifier.height(60.dp), onClick = onAdd) {
                Spacer(Modifier.width(24.dp))
                T("اختاري صور", 22.sp, weight = 600, color = Color.White)
                Spacer(Modifier.width(24.dp))
            }
        }
        return
    }

    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(photos.size) {
        if (idx >= photos.size) idx = 0
        while (true) {
            delay(60_000)
            idx = (idx + 1) % photos.size
        }
    }
    val safe = idx.coerceIn(0, photos.size - 1)

    Box(modifier.clickable { idx = (safe + 1) % photos.size }) {
        Crossfade(targetState = photos[safe], animationSpec = tween(900), label = "photo") { file ->
            val bmp = remember(file.path) { PhotoStore.load(file) }
            if (bmp != null) {
                Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(p.soft))
            }
        }
        if (photos.size > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 128.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val shown = min(photos.size, 8)
                for (i in 0 until shown) {
                    val on = i == safe % shown
                    Box(
                        Modifier
                            .width(if (on) 22.dp else 6.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = if (on) 1f else 0.6f))
                    )
                }
            }
        }
    }
}
