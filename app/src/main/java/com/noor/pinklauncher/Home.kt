package com.noor.pinklauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val arDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
fun toArabicDigits(n: Int): String = n.toString().map { if (it.isDigit()) arDigits[it - '0'] else it }.joinToString("")

// خلفية فيها توهج وردي وخطوط منحنية رفيعة
@Composable
fun SilkBackground(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ribbon = ImageBitmap.imageResource(R.drawable.emoji_ribbon)
    val teddy = ImageBitmap.imageResource(R.drawable.emoji_teddy)
    Canvas(modifier) {
        val sx = size.width / 1280f
        val sy = size.height / 720f
        drawRect(p.bg)
        drawCircle(
            Brush.radialGradient(listOf(p.glow1.copy(alpha = 0.9f), Color.Transparent), Offset(1180 * sx, 80 * sy), 360 * sx),
            radius = 360 * sx, center = Offset(1180 * sx, 80 * sy),
        )
        drawCircle(
            Brush.radialGradient(listOf(p.glow2.copy(alpha = 0.8f), Color.Transparent), Offset(120 * sx, 660 * sy), 420 * sx),
            radius = 420 * sx, center = Offset(120 * sx, 660 * sy),
        )
        fun wave(y0: Float, a: Float, b: Float, c: Float, color: Color, w: Float) {
            val path = Path().apply {
                moveTo(-40 * sx, y0 * sy)
                cubicTo(260 * sx, a * sy, 520 * sx, b * sy, 860 * sx, c * sy)
                cubicTo(1100 * sx, (c - 90) * sy, 1220 * sx, (c - 140) * sy, 1320 * sx, (c - 50) * sy)
            }
            drawPath(path, color, style = Stroke(w))
        }
        wave(560f, 430f, 690f, 520f, p.accent.copy(alpha = 0.10f), 1.5f)
        wave(590f, 470f, 720f, 550f, p.gold.copy(alpha = 0.35f), 1f)
        wave(620f, 510f, 750f, 580f, p.accent.copy(alpha = 0.07f), 1.5f)

        // نقشة فيونكات ودباديب خفيفة
        val alpha = if (p.dark) 0.14f else 0.28f
        val tileW = 230f * sx
        val tileH = 210f * sx
        val items = listOf(
            listOf(0f, 16f, 18f, 46f, -14f), listOf(1f, 132f, 44f, 52f, 8f),
            listOf(0f, 110f, 146f, 36f, 16f), listOf(1f, 14f, 128f, 40f, -10f),
        )
        var ty = 0f
        while (ty < size.height) {
            var tx = 0f
            while (tx < size.width) {
                for (it in items) {
                    val img = if (it[0] == 0f) ribbon else teddy
                    val w = it[3] * sx
                    withTransform({
                        translate(tx + it[1] * sx + w / 2f, ty + it[2] * sx + w / 2f)
                        rotate(it[4], pivot = Offset.Zero)
                    }) {
                        drawImage(
                            img,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(img.width, img.height),
                            dstOffset = IntOffset((-w / 2f).toInt(), (-w / 2f).toInt()),
                            dstSize = IntSize(w.toInt(), w.toInt()),
                            alpha = alpha,
                        )
                    }
                }
                tx += tileW
            }
            ty += tileH
        }
    }
}

// ---------------- كارت الساعة والطقس ----------------
@Composable
fun ClockCard(now: Calendar, weather: WeatherNow?, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val hour24 = now.get(Calendar.HOUR_OF_DAY)
    val hour12 = now.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    val greeting = if (hour24 in 4..11) "صباح الخير يا نور" else "مساء الخير يا نور"
    val date = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(now.time)

    Column(
        modifier
            .glass(p)
            .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 16.dp),
    ) {
        // الجزء ده بياخد المساحة الفاضية، والطقس تحت دايمًا ظاهر
        Column(Modifier.weight(1f).fillMaxWidth().clipToBounds(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(greeting, 26.sp, weight = 500, color = p.accentText, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Image(painterResource(R.drawable.emoji_blossom), contentDescription = null, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                T(String.format(Locale.US, "%02d", hour12), 112.sp, weight = 200, lineHeight = 104.sp, letterSpacing = (-3).sp, tight = true, maxLines = 1)
                T(String.format(Locale.US, "%02d", now.get(Calendar.MINUTE)), 112.sp, weight = 200, color = p.accent, lineHeight = 104.sp, letterSpacing = (-3).sp, tight = true, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
            T(date, 19.sp, color = p.muted, maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))

        val (desc, icon) = if (weather != null) WeatherRepo.describe(weather.code) else ("الطقس" to WeatherRepo.describe(0).second)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(p.chip)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = p.accent, modifier = Modifier.size(32.dp))
                T(desc, 18.sp, weight = 500, modifier = Modifier.weight(1f), maxLines = 1)
                T(if (weather != null) "${weather.temp}°" else "--°", 38.sp, weight = 300, tight = true, maxLines = 1)
            }
            GoldDivider(Modifier.fillMaxWidth().height(1.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("العظمى ", 16.sp, color = p.muted)
                    T(if (weather != null) "${weather.max}°" else "--", 16.sp, weight = 500)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("الصغرى ", 16.sp, color = p.muted)
                    T(if (weather != null) "${weather.min}°" else "--", 16.sp, weight = 500)
                }
            }
        }
    }
}

// ---------------- ويدجت الخطوات ----------------
@Composable
fun StepsCard(
    mode: Int,
    idx: Int,
    steps: List<String>,
    onMode: (Int) -> Unit,
    onIdx: (Int) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPal.current
    // في "قبل ما أتحرك" أول كارت هو دعاء الركوب
    val items = if (mode == 0) listOf("__DUA__") + steps else steps
    val total = items.size
    val off = if (mode == 0) 1 else 0
    val finished = idx >= total
    val isDua = mode == 0 && idx == 0
    val stepNo = idx + 1 - off
    val doneMsg = if (mode == 0) "يلا بينا، طريق السلامة" else "ركنتي، حمد الله على السلامة"

    Box(modifier.glass(p)) {
        if (!finished && !isDua) {
            T(
                toArabicDigits(stepNo), 180.sp, weight = 200, color = p.numTint, tight = true,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 18.dp),
            )
        }
        Column(Modifier.fillMaxSize().padding(start = 26.dp, end = 26.dp, top = 14.dp, bottom = 22.dp)) {
            // الاختيار بين الروتينين
            Column {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    listOf("قبل ما أتحرك", "لما أوقف").forEachIndexed { i, label ->
                        val on = i == mode
                        Column(Modifier.width(IntrinsicSize.Max).clickable { onMode(i) }) {
                            T(label, 20.sp, weight = if (on) 700 else 500, color = if (on) p.ink else p.muted, maxLines = 1,
                                modifier = Modifier.padding(top = 14.dp, bottom = 10.dp))
                            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (on) p.accent else Color.Transparent))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).clickable { onEdit() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "تعديل الخطوات", tint = p.muted, modifier = Modifier.size(22.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            }

            Column(
                Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                when {
                    finished -> {
                        T("خلصتي", 18.sp, weight = 500, color = p.gold2)
                        Spacer(Modifier.height(12.dp))
                        T(doneMsg, 34.sp, weight = 600, lineHeight = 50.sp)
                    }
                    isDua -> DuaBlock()
                    else -> {
                        T("الخطوة ${toArabicDigits(stepNo)} من ${toArabicDigits(total - off)}", 18.sp, weight = 500, color = p.gold2)
                        Spacer(Modifier.height(14.dp))
                        T(items[idx], 34.sp, weight = 600, lineHeight = 49.sp)
                        if (idx + 1 < total) {
                            Spacer(Modifier.height(14.dp))
                            T("بعدها: ${items[idx + 1]}", 18.sp, color = p.muted, lineHeight = 27.sp)
                        }
                    }
                }
            }

            // شريط التقدم
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in 0 until total) {
                    val current = i == idx && !finished
                    val past = i < idx || finished
                    Box(
                        Modifier
                            .weight(if (current) 3f else 1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                when {
                                    current -> p.accent
                                    past -> p.accentText.copy(alpha = 0.45f)
                                    else -> p.soft
                                }
                            )
                    )
                }
            }

            // الأزرار
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier
                        .height(72.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .clickable(enabled = idx > 0) { onIdx(idx - 1) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, tint = p.muted, modifier = Modifier.size(24.dp))
                    T("السابق", 21.sp, weight = 500, color = if (idx > 0) p.muted else p.muted.copy(alpha = 0.4f))
                }
                val reading = isDua && DuaPlayer.playing
                val label = when {
                    reading -> "تم"
                    finished -> "من الأول"
                    idx + 1 == total -> "خلصت"
                    else -> "التالي"
                }
                PinkButton(
                    Modifier.weight(1f).height(72.dp),
                    onClick = {
                        when {
                            reading -> DuaPlayer.finish()
                            finished -> onIdx(0)
                            else -> onIdx(idx + 1)
                        }
                    },
                ) {
                    T(label, 27.sp, weight = 600, color = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        if (reading) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DuaBlock() {
    val p = LocalPal.current
    val fonts = LocalFonts.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val ctx = LocalContext.current
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("دعاء الركوب", 18.sp, weight = 500, color = p.gold2)
            Spacer(Modifier.weight(1f))
            if (DuaPlayer.playing) {
                // الأدعية شغالة دلوقتي
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(p.chip).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = p.accentText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    T("بيتقرأ الآن", 15.sp, weight = 500, color = p.accentText)
                }
            } else {
                // اسمعيه تاني
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).clickable { DuaPlayer.play(ctx) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = p.muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    T("اسمعيه", 15.sp, color = p.muted)
                }
            }
        }
        T(
            "سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ، وَإِنَّا إِلَىٰ رَبِّنَا لَمُنقَلِبُونَ",
            27.sp, family = fonts.quran, lineHeight = 50.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("الحمد لله", "الله أكبر").forEach { s ->
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(p.chip).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    T("$s ", 17.sp, weight = 500)
                    T("×٣", 17.sp, weight = 500, color = p.accentText)
                }
            }
        }
        T("سبحانك إني ظلمت نفسي فاغفر لي، فإنه لا يغفر الذنوب إلا أنت", 17.sp, color = p.muted, lineHeight = 27.sp)
    }
}

@Composable
fun PinkButton(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .shadow(14.dp, shape, ambientColor = p.accent, spotColor = p.accent)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(p.btnTop, p.btnBottom)))
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

// ---------------- الشريط السفلي ----------------
private data class DockItem(val label: String, val icon: ImageVector, val action: (android.content.Context) -> Unit)

@Composable
fun BottomBar(onApps: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        PinkButton(Modifier.width(300.dp).fillMaxHeight(), onClick = { AppActions.carPlay(ctx) }) {
            Box(
                Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PhoneIphone, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(18.dp))
            T("CarPlay", 30.sp, weight = 600, color = Color.White)
        }

        val items = listOf(
            DockItem("يوتيوب", Icons.Outlined.OndemandVideo) { AppActions.youtube(it) },
            DockItem("الخرائط", Icons.Outlined.Map) { AppActions.maps(it) },
            DockItem("الموسيقى", Icons.Outlined.MusicNote) { AppActions.music(it) },
            DockItem("بلوتوث", Icons.Outlined.Bluetooth) { AppActions.bluetooth(it) },
            DockItem("واي فاي", Icons.Outlined.Wifi) { AppActions.wifi(it) },
            DockItem("التطبيقات", Icons.Outlined.Apps) { onApps() },
            DockItem("الإعدادات", Icons.Outlined.Tune) { AppActions.settings(it) },
        )
        Row(
            Modifier.weight(1f).fillMaxHeight().glass(p, 52.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                if (i > 0) Box(Modifier.width(1.dp).height(64.dp).background(p.line))
                Column(
                    Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(20.dp)).clickable { item.action(ctx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(6.dp))
                    T(item.label, 16.sp, weight = 500, maxLines = 1)
                }
            }
        }
    }
}

// ---------------- الشاشة الرئيسية كاملة ----------------
@Composable
fun HomeScreen(
    now: Calendar,
    weather: WeatherNow?,
    loc: CarLocation?,
    trip: TripInfo,
    mode: Int,
    idx: Int,
    steps: List<String>,
    onMode: (Int) -> Unit,
    onIdx: (Int) -> Unit,
    onEdit: () -> Unit,
    onApps: () -> Unit,
) {
    val p = LocalPal.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ClockCard(now, weather, Modifier.width(300.dp).fillMaxHeight())
            MiddleWidget(loc, trip, Modifier.weight(1f).fillMaxHeight())
            StepsCard(mode, idx, steps, onMode, onIdx, onEdit, Modifier.width(390.dp).fillMaxHeight())
        }
        BottomBar(onApps, Modifier.fillMaxWidth().height(104.dp))
    }
}
