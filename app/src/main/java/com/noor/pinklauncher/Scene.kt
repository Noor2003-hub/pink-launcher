package com.noor.pinklauncher

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class ScenePal(
    val skyTop: Color, val skyBot: Color, val orb: Color, val orbGlow: Color,
    val far: Color, val mid: Color, val near: Color, val road: Color, val lane: Color, val shoulder: Color,
    val carBody: Color, val carShade: Color, val glass: Color, val glassHi: Color, val tyre: Color, val rim: Color,
    val headlight: Color, val tail: Color, val window: Color?,
)

private val DayScene = ScenePal(
    skyTop = Color(0xFFF6C9D9), skyBot = Color(0xFFFCEAF0), orb = Color(0xFFFFF7F9), orbGlow = Color(1f, 1f, 1f, 0.45f),
    far = Color(0xFFEDC6D4), mid = Color(0xFFE2AFC3), near = Color(0xFFD99BB3), road = Color(0xFFC98FA6),
    lane = Color(1f, 1f, 1f, 0.85f), shoulder = Color(0xFFE7BACB),
    carBody = Color(0xFFFFFFFF), carShade = Color(0xFFEADBE1), glass = Color(0xFF5A3446), glassHi = Color(1f, 1f, 1f, 0.35f),
    tyre = Color(0xFF3A2230), rim = Color(0xFFE9DCE2), headlight = Color(0xFFF6D6A8), tail = Color(0xFFC2375F), window = null,
)

private val NightScene = ScenePal(
    skyTop = Color(0xFF24151F), skyBot = Color(0xFF4A2A3B), orb = Color(0xFFF6E7EE), orbGlow = Color(0.965f, 0.906f, 0.933f, 0.18f),
    far = Color(0xFF5A3448), mid = Color(0xFF47283A), near = Color(0xFF3A2130), road = Color(0xFF2E1C26),
    lane = Color(1f, 0.9f, 0.94f, 0.55f), shoulder = Color(0xFF563445),
    carBody = Color(0xFFF4EEF1), carShade = Color(0xFFD8CBD2), glass = Color(0xFF3B2433), glassHi = Color(1f, 1f, 1f, 0.18f),
    tyre = Color(0xFF1E1218), rim = Color(0xFFBFAEB8), headlight = Color(1f, 0.94f, 0.78f, 0.9f), tail = Color(0xFFE0466F),
    window = Color(1f, 0.86f, 0.67f, 0.85f),
)

/** مشهد متحرك: عربية ماشية على الطريق، وسرعة الحركة على حسب سرعة العربية الحقيقية */
@Composable
fun DrivingScene(kmh: Int, dark: Boolean, modifier: Modifier = Modifier) {
    var time by remember { mutableFloatStateOf(0f) }
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableFloatStateOf(500f) }
    val speed by rememberUpdatedState(kmh)

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    time += dt
                    val v = speed.coerceIn(0, 140)
                    if (v >= 2) offset += v / 60f * width * 0.9f * dt
                }
                last = now
            }
        }
    }

    val pal = if (dark) NightScene else DayScene
    Canvas(modifier) {
        width = size.width
        drawScene(pal, dark, time, offset, speed >= 2)
    }
}

private fun DrawScope.drawScene(P: ScenePal, dark: Boolean, t: Float, offset: Float, moving: Boolean) {
    val W = size.width
    val H = size.height
    val roadTop = H * 0.70f

    // السما
    drawRect(Brush.verticalGradient(listOf(P.skyTop, P.skyBot), 0f, roadTop), size = Size(W, H))

    // النجوم
    if (dark) {
        for (i in 0 until 40) {
            val x = (i * 97.3f * (W / 1000f)) % W
            val y = (i * 53.7f * (H / 420f)) % (roadTop * 0.6f)
            val a = 0.35f + 0.35f * sin(t * 1.5f + i)
            drawCircle(Color(1f, 0.94f, 0.97f, a.coerceIn(0f, 1f)), radius = (1.4f + (i % 3) * 0.5f) * (H / 420f) * 2f, center = Offset(x, y))
        }
    }

    // الشمس أو القمر
    val orbC = Offset(W * 0.72f, H * 0.30f)
    val orbR = H * 0.11f
    drawCircle(P.orbGlow, orbR * 2.1f, orbC)
    drawCircle(P.orb, orbR, orbC)

    // سحاب
    if (!dark) {
        val period = W * 1.3f
        for (i in 0 until 3) {
            val raw = i * W * 0.42f - t * 8f - offset * 0.05f
            val cx = ((raw % period) + period) % period - W * 0.15f
            val cy = H * (0.18f + 0.1f * i)
            drawOval(Color(1f, 1f, 1f, 0.55f), Offset(cx - W * 0.07f, cy - H * 0.035f), Size(W * 0.14f, H * 0.07f))
            drawOval(Color(1f, 1f, 1f, 0.55f), Offset(cx, cy - H * 0.02f), Size(W * 0.10f, H * 0.06f))
        }
    }

    // المدينة وأبراج الكويت
    drawSkyline(P, dark, roadTop, offset * 0.12f)

    // الكثبان
    val midOff = offset * 0.35f
    val dunes = Path().apply {
        moveTo(0f, roadTop)
        var x = 0f
        while (x <= W) {
            val xx = x + midOff
            lineTo(x, roadTop - H * 0.06f - sin(xx / W * 6.28f * 1.3f) * H * 0.035f - sin(xx / W * 6.28f * 3.1f) * H * 0.015f)
            x += 10f
        }
        lineTo(W, roadTop)
        close()
    }
    drawPath(dunes, P.mid)

    // النخل
    val palmOff = offset * 0.6f
    val spacing = W * 0.34f
    for (k in -1 until 5) {
        val p4 = spacing * 4
        val x = (((k * spacing - palmOff) % p4) + p4) % p4 - spacing * 0.5f
        drawPalm(x, roadTop + 2f, H * (0.30f + 0.06f * ((k + 5) % 3)), P.near, t)
    }

    // الطريق
    drawRect(P.shoulder, Offset(0f, roadTop), Size(W, H * 0.04f))
    drawRect(P.road, Offset(0f, roadTop + H * 0.04f), Size(W, H))
    val dash = W * 0.09f
    val gap = W * 0.07f
    val ly = roadTop + H * 0.19f
    val lo = offset % (dash + gap)
    var dx = -lo
    while (dx < W) {
        drawRoundRect(P.lane, Offset(dx, ly), Size(dash, H * 0.018f), androidx.compose.ui.geometry.CornerRadius(H * 0.009f))
        dx += dash + gap
    }

    // العربية
    val bob = sin(t * 9f) * 0.6f * (if (moving) 1f else 0.4f)
    drawCar(W * 0.40f, roadTop + H * 0.13f + bob, H * 0.0042f, offset, P, dark)
}

private fun DrawScope.drawSkyline(P: ScenePal, dark: Boolean, base: Float, off: Float) {
    val W = size.width
    val H = size.height
    val period = W * 1.2f
    val bs = listOf(
        Triple(0.02f, 0.10f, 0.05f), Triple(0.08f, 0.16f, 0.04f), Triple(0.13f, 0.08f, 0.06f), Triple(0.20f, 0.20f, 0.035f),
        Triple(0.24f, 0.12f, 0.05f), Triple(0.55f, 0.14f, 0.05f), Triple(0.61f, 0.22f, 0.04f), Triple(0.66f, 0.10f, 0.06f),
        Triple(0.80f, 0.17f, 0.045f), Triple(0.86f, 0.09f, 0.06f), Triple(0.93f, 0.13f, 0.04f),
    )
    for (rep in -1..1) {
        val bx = rep * period - (off % period)
        for ((x, h, w) in bs) {
            drawRect(P.far, Offset(bx + x * period, base - H * h - H * 0.05f), Size(w * period * 0.8f, H * h + H * 0.05f))
            val win = P.window
            if (dark && win != null) {
                for (j in 0 until 4) {
                    if (((x * 100).toInt() + j) % 3 != 0) {
                        drawRect(win, Offset(bx + x * period + w * period * 0.25f, base - H * h + H * 0.02f + j * H * 0.03f), Size(2.5f * H / 210f, 2.5f * H / 210f))
                    }
                }
            }
        }
        drawTowers(bx + period * 0.40f, base - H * 0.05f, P.far)
    }
}

private fun DrawScope.drawTowers(x: Float, base: Float, col: Color) {
    val H = size.height
    drawLine(col, Offset(x, base), Offset(x, base - H * 0.55f), H * 0.018f)
    drawCircle(col, H * 0.045f, Offset(x, base - H * 0.33f))
    drawCircle(col, H * 0.028f, Offset(x, base - H * 0.45f))
    drawLine(col, Offset(x, base - H * 0.62f), Offset(x, base - H * 0.55f), H * 0.008f)
    val x2 = x + H * 0.11f
    drawLine(col, Offset(x2, base), Offset(x2, base - H * 0.40f), H * 0.015f)
    drawCircle(col, H * 0.038f, Offset(x2, base - H * 0.27f))
    drawLine(col, Offset(x2, base - H * 0.46f), Offset(x2, base - H * 0.40f), H * 0.006f)
    val x3 = x - H * 0.08f
    drawLine(col, Offset(x3, base), Offset(x3, base - H * 0.22f), H * 0.012f)
}

private fun DrawScope.drawPalm(x: Float, base: Float, h: Float, col: Color, t: Float) {
    val trunk = Path().apply {
        moveTo(x, base)
        quadraticBezierTo(x + h * 0.08f, base - h * 0.5f, x + h * 0.03f, base - h)
    }
    drawPath(trunk, col, style = Stroke(h * 0.06f, cap = StrokeCap.Round))
    val tx = x + h * 0.03f
    val ty = base - h
    val sway = sin(t * 1.2f + x) * 0.04f
    for (i in 0 until 7) {
        val a = (-PI / 2).toFloat() + (i - 3) * 0.55f + sway
        val len = h * 0.38f
        val leaf = Path().apply {
            moveTo(tx, ty)
            quadraticBezierTo(tx + cos(a) * len * 0.6f, ty + sin(a) * len * 0.6f - h * 0.05f, tx + cos(a) * len, ty + sin(a) * len + h * 0.12f)
        }
        drawPath(leaf, col, style = Stroke(h * 0.035f, cap = StrokeCap.Round))
    }
}

// سيدان شبه الأكسنت، متجهة لليسار (الرسم معمول على مساحة 200×62)
private fun DrawScope.drawCar(cx: Float, ground: Float, s: Float, off: Float, P: ScenePal, dark: Boolean) {
    withTransform({
        translate(cx, ground)
        scale(-s, s, pivot = Offset.Zero)
        translate(-100f, -62f)
    }) {
        // الضل
        drawOval(Color(0.24f, 0.08f, 0.16f, 0.18f), Offset(8f, 57f), Size(184f, 10f))

        // الجسم
        val body = Path().apply {
            moveTo(8f, 50f)
            lineTo(6f, 40f)
            quadraticBezierTo(7f, 32f, 16f, 30f)
            lineTo(40f, 28f)
            quadraticBezierTo(52f, 14f, 66f, 11f)
            lineTo(108f, 10f)
            quadraticBezierTo(124f, 12f, 140f, 26f)
            quadraticBezierTo(172f, 29f, 188f, 33f)
            quadraticBezierTo(197f, 36f, 197f, 44f)
            lineTo(196f, 52f)
            quadraticBezierTo(194f, 55f, 188f, 55f)
            lineTo(173f, 55f)
            arcTo(Rect(Offset(158f, 55f), 15f), 0f, -180f, false)
            lineTo(59f, 55f)
            arcTo(Rect(Offset(44f, 55f), 15f), 0f, -180f, false)
            lineTo(14f, 55f)
            quadraticBezierTo(8f, 55f, 8f, 50f)
            close()
        }
        drawPath(body, P.carBody)
        drawRect(P.carShade, Offset(10f, 44f), Size(186f, 4f))

        // الزجاج
        val glass = Path().apply {
            moveTo(44f, 28f)
            quadraticBezierTo(55f, 16f, 67f, 14f)
            lineTo(106f, 13f)
            quadraticBezierTo(120f, 15f, 133f, 27f)
            close()
        }
        drawPath(glass, P.glass)
        drawRect(P.carBody, Offset(88f, 12f), Size(4f, 16f))
        val hi = Path().apply { moveTo(96f, 15f); lineTo(106f, 15f); lineTo(100f, 26f); lineTo(92f, 26f); close() }
        drawPath(hi, P.glassHi)

        // الأوكر والمراية
        drawRect(P.carShade, Offset(70f, 33f), Size(8f, 2f))
        drawRect(P.carShade, Offset(112f, 33f), Size(8f, 2f))
        val mirror = Path().apply { moveTo(134f, 26f); lineTo(141f, 24f); lineTo(141f, 29f); lineTo(135f, 29f); close() }
        drawPath(mirror, P.carShade)

        // الأنوار
        val head = Path().apply { moveTo(182f, 33f); quadraticBezierTo(193f, 35f, 195f, 40f); lineTo(184f, 38f); close() }
        drawPath(head, P.headlight)
        val tail = Path().apply { moveTo(7f, 34f); lineTo(16f, 32f); lineTo(16f, 37f); lineTo(7f, 38f); close() }
        drawPath(tail, P.tail)
        if (dark) {
            val beam = Path().apply { moveTo(195f, 38f); lineTo(300f, 30f); lineTo(300f, 62f); lineTo(195f, 44f); close() }
            drawPath(
                beam,
                Brush.horizontalGradient(listOf(Color(1f, 0.94f, 0.78f, 0.55f), Color(1f, 0.94f, 0.78f, 0f)), 196f, 300f),
            )
        }

        // العجل
        val rot = off / (12.5f * s)
        for (wx in listOf(44f, 158f)) {
            val c = Offset(wx, 55f)
            drawCircle(P.tyre, 12.5f, c)
            drawCircle(P.rim, 7f, c)
            for (i in 0 until 5) {
                val a = rot + i * 1.2566f
                drawLine(P.tyre, c, Offset(wx + cos(a) * 7f, 55f + sin(a) * 7f), 1.6f)
            }
            drawCircle(P.tyre, 2f, c)
        }
    }
}
