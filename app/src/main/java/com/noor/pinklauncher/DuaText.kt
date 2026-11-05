package com.noor.pinklauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** جملة من الدعاء ووقت بدايتها في ملف الصوت. */
private class Phrase(val text: String, val startMs: Int)

/** فقرة = مجموعة جمل بتتكتب ورا بعض. */
private class Para(val title: String?, val phrases: List<Phrase>)

private val PARAS = listOf(
    Para(
        "دعاء الركوب",
        listOf(
            Phrase("بِسْمِ اللَّهِ، ", 400),
            Phrase("وَالْحَمْدُ لِلَّهِ، ", 2260),
            Phrase("سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ، ", 4400),
            Phrase("وَإِنَّا إِلَىٰ رَبِّنَا لَمُنقَلِبُونَ", 10120),
        ),
    ),
    Para(
        null,
        listOf(
            Phrase("الْحَمْدُ لِلَّهِ، ", 13880),
            Phrase("الْحَمْدُ لِلَّهِ، ", 15440),
            Phrase("الْحَمْدُ لِلَّهِ، ", 17060),
            Phrase("اللَّهُ أَكْبَرُ، ", 18880),
            Phrase("اللَّهُ أَكْبَرُ، ", 20700),
            Phrase("اللَّهُ أَكْبَرُ", 22520),
        ),
    ),
    Para(
        "أدعية الطريق",
        listOf(
            Phrase("بِسْمِ اللَّهِ، ", 25480),
            Phrase("تَوَكَّلْتُ عَلَى اللَّهِ، ", 27240),
            Phrase("وَلَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", 29580),
        ),
    ),
    Para(
        null,
        listOf(
            Phrase("بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ، ", 33460),
            Phrase("وَهُوَ السَّمِيعُ الْعَلِيمُ", 39360),
        ),
    ),
    Para(
        null,
        listOf(
            Phrase("حَسْبِيَ اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ، عَلَيْهِ تَوَكَّلْتُ، وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ", 41520),
        ),
    ),
    Para(
        null,
        listOf(
            Phrase("اللَّهُمَّ إِنِّي أَعُوذُ بِكَ أَنْ أَضِلَّ أَوْ أُضَلَّ، ", 48400),
            Phrase("أَوْ أَزِلَّ أَوْ أُزَلَّ، ", 52620),
            Phrase("أَوْ أَظْلِمَ أَوْ أُظْلَمَ، ", 55440),
            Phrase("أَوْ أَجْهَلَ أَوْ يُجْهَلَ عَلَيَّ", 58120),
        ),
    ),
)

/** نص الأدعية كله، والجملة اللي بتتقرأ دلوقتي ملوّنة، وبيعمل سكرول لوحده. */
@Composable
fun DuaBlock(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val fonts = LocalFonts.current
    val density = LocalDensity.current

    // مكان القراءة: بنقرأه كل شوية طول ما الأدعية شغالة
    var pos by remember { mutableIntStateOf(-1) }
    val playing = DuaPlayer.playing
    LaunchedEffect(playing) {
        if (!playing) { pos = -1; return@LaunchedEffect }
        while (true) {
            pos = DuaPlayer.positionMs()
            delay(120)
        }
    }

    // الجملة الحالية: آخر جملة بدأت (بنبدأ نلوّنها قبلها بشوية)
    var cur = -1 to -1
    if (pos >= 0) {
        PARAS.forEachIndexed { pi, para ->
            para.phrases.forEachIndexed { fi, ph -> if (ph.startMs - 150 <= pos) cur = pi to fi }
        }
    }

    val scroll = rememberScrollState()
    val paraTop = remember { mutableStateMapOf<Int, Float>() }
    val layouts = remember { mutableStateMapOf<Int, TextLayoutResult>() }
    val textTop = remember { mutableStateMapOf<Int, Float>() }

    // سكرول تلقائي: نخلي السطر اللي بيتقرأ قريب من فوق
    LaunchedEffect(cur) {
        val (pi, fi) = cur
        if (pi < 0) return@LaunchedEffect
        val layout = layouts[pi] ?: return@LaunchedEffect
        val charStart = PARAS[pi].phrases.take(fi).sumOf { it.text.length }
        val line = layout.getLineForOffset(charStart.coerceAtMost(layout.layoutInput.text.length - 1).coerceAtLeast(0))
        val y = (paraTop[pi] ?: 0f) + (textTop[pi] ?: 0f) + layout.getLineTop(line)
        val target = (y - with(density) { 40.dp.toPx() }).toInt().coerceIn(0, scroll.maxValue)
        if (kotlin.math.abs(target - scroll.value) > 4) scroll.animateScrollTo(target)
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("دعاء الركوب", 18.sp, weight = 500, color = p.gold2)
            Spacer(Modifier.weight(1f))
            if (playing) {
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(p.chip).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (DuaPlayer.paused) Icons.Rounded.Pause else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null, tint = p.accentText, modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    T(if (DuaPlayer.paused) "متوقف" else "بيتقرأ الآن", 15.sp, weight = 500, color = p.accentText)
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(bottom = 24.dp)) {
                PARAS.forEachIndexed { pi, para ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = if (pi == 0) 0.dp else if (para.title != null) 18.dp else 10.dp)
                            .onGloballyPositioned { paraTop[pi] = it.positionInParent().y },
                    ) {
                        if (para.title != null && pi != 0) {
                            T(para.title, 16.sp, weight = 500, color = p.gold2)
                            Spacer(Modifier.height(6.dp))
                        }
                        val text = buildAnnotatedString {
                            para.phrases.forEachIndexed { fi, ph ->
                                val now = cur.first == pi && cur.second == fi
                                withStyle(SpanStyle(color = if (now) p.accentText else if (cur.first >= 0) p.ink.copy(alpha = 0.55f) else p.ink)) {
                                    append(ph.text)
                                }
                            }
                        }
                        Text(
                            text,
                            modifier = Modifier.fillMaxWidth().onGloballyPositioned { textTop[pi] = it.positionInParent().y },
                            style = TextStyle(fontFamily = fonts.quran, fontSize = 25.sp, lineHeight = 46.sp, color = p.ink),
                            onTextLayout = { layouts[pi] = it },
                        )
                    }
                }
            }
        }
    }
}
