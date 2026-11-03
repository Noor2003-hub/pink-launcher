package com.noor.pinklauncher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

// ألوان الشاشة: نهاري وليلي
data class Pal(
    val dark: Boolean,
    val bg: Color, val ink: Color, val muted: Color,
    val accent: Color, val accentText: Color,
    val gold: Color, val gold2: Color, val goldLine: Color,
    val glass: Color, val rim: Color, val chip: Color, val soft: Color,
    val numTint: Color, val line: Color,
    val glow1: Color, val glow2: Color,
    val btnTop: Color, val btnBottom: Color, val shadow: Color,
)

val LightPal = Pal(
    dark = false,
    bg = Color(0xFFF8E9EF), ink = Color(0xFF3A2230), muted = Color(0xFF74505F),
    accent = Color(0xFFB13E66), accentText = Color(0xFFA3355C),
    gold = Color(0xFFB8935A), gold2 = Color(0xFF8E6A35), goldLine = Color(0x73B8935A),
    glass = Color(0xE6FFFAFC), rim = Color(0xF2FFFFFF), chip = Color(0x10B13E66), soft = Color(0xFFF7E1E9),
    numTint = Color(0x14B13E66), line = Color(0xFFF0D6DF),
    glow1 = Color(0xFFFBD3E2), glow2 = Color(0xFFF3D9EC),
    btnTop = Color(0xFFC2507A), btnBottom = Color(0xFFA2355C), shadow = Color(0xFF962855),
)

val DarkPal = Pal(
    dark = true,
    bg = Color(0xFF170E13), ink = Color(0xFFFAEDF2), muted = Color(0xFFD2B3C0),
    accent = Color(0xFFD0668C), accentText = Color(0xFFF4A6C0),
    gold = Color(0xFFC9A86E), gold2 = Color(0xFFD9BC86), goldLine = Color(0x73C9A86E),
    glass = Color(0xEB2A1A23), rim = Color(0x1AFFDCEB), chip = Color(0x10FFDCEB), soft = Color(0xFF3A2730),
    numTint = Color(0x1AF4A6C0), line = Color(0xFF3A2830),
    glow1 = Color(0xFF5A2A43), glow2 = Color(0xFF3E2440),
    btnTop = Color(0xFFD86F95), btnBottom = Color(0xFFB24B72), shadow = Color(0xFF000000),
)

// خط Alexandria (عربي + لاتيني) وخط أميري للآية
class Fonts(context: Context) {
    private val ar = mapOf(
        200 to R.font.alex_ar_200, 300 to R.font.alex_ar_300, 400 to R.font.alex_ar_400,
        500 to R.font.alex_ar_500, 600 to R.font.alex_ar_600, 700 to R.font.alex_ar_700,
    )
    private val la = mapOf(
        200 to R.font.alex_la_200, 300 to R.font.alex_la_300, 400 to R.font.alex_la_400,
        500 to R.font.alex_la_500, 600 to R.font.alex_la_600, 700 to R.font.alex_la_700,
    )
    private val families: Map<Int, FontFamily> = ar.keys.associateWith { w -> build(context, ar.getValue(w), la.getValue(w)) }

    val quran: FontFamily = FontFamily(androidx.compose.ui.text.font.Font(R.font.amiri_700, FontWeight.Bold))

    fun w(weight: Int): FontFamily {
        val key = families.keys.minByOrNull { kotlin.math.abs(it - weight) } ?: 400
        return families.getValue(key)
    }

    private fun build(context: Context, arRes: Int, laRes: Int): FontFamily {
        return try {
            val arFamily = android.graphics.fonts.FontFamily.Builder(
                android.graphics.fonts.Font.Builder(context.resources, arRes).build()
            ).build()
            val laFamily = android.graphics.fonts.FontFamily.Builder(
                android.graphics.fonts.Font.Builder(context.resources, laRes).build()
            ).build()
            val tf = android.graphics.Typeface.CustomFallbackBuilder(arFamily)
                .addCustomFallback(laFamily)
                .setSystemFallback("sans-serif")
                .build()
            FontFamily(androidx.compose.ui.text.font.Typeface(tf))
        } catch (e: Exception) {
            FontFamily.SansSerif
        }
    }
}

val LocalFonts = staticCompositionLocalOf<Fonts> { error("Fonts not provided") }
val LocalPal = staticCompositionLocalOf { LightPal }

// نص بخط Alexandria
@Composable
fun T(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    weight: Int = 400,
    color: Color = LocalPal.current.ink,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    family: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    tight: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        softWrap = maxLines != 1,
        textAlign = align,
        style = TextStyle(
            fontFamily = family ?: LocalFonts.current.w(weight),
            fontSize = size,
            lineHeight = lineHeight,
            letterSpacing = letterSpacing,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = if (tight) LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both) else null,
        ),
    )
}

// كارت زجاجي بضل وردي
fun Modifier.glass(p: Pal, radius: Dp = 32.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .shadow(elevation = 16.dp, shape = shape, ambientColor = p.shadow, spotColor = p.shadow)
        .clip(shape)
        .background(p.glass)
        .border(1.dp, p.rim, shape)
}

@Composable
fun GoldDivider(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    Box(modifier.background(p.goldLine))
}
