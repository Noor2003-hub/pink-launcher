package com.noor.pinklauncher

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private fun rnd(i: Int): Float {
    val x = sin(i * 127.1 + 311.7) * 43758.5453
    return (x - floor(x)).toFloat()
}

private fun wrap(x: Float, period: Float): Float = ((x % period) + period) % period

/** صورة العربية في حقل الورد، مع حركة خفيفة: ورد بيتمايل، بتلات، كور نور بالنهار، ونجوم بالليل */
@Composable
fun PhotoScene(dark: Boolean, modifier: Modifier = Modifier) {
    val day = ImageBitmap.imageResource(R.drawable.scene_day)
    val night = ImageBitmap.imageResource(R.drawable.scene_night)
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) time += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
            }
        }
    }

    Canvas(modifier) {
        drawPhotoScene(if (dark) night else day, dark, time)
    }
}

private fun DrawScope.drawPhotoScene(img: ImageBitmap, dark: Boolean, t: Float) {
    val W = size.width
    val H = size.height
    val iw = img.width.toFloat()
    val ih = img.height.toFloat()

    // تكبير بطيء جدًا كأن الصورة بتتنفس
    val breathe = 1f + 0.015f * (0.5f + 0.5f * sin(t * 0.25f))
    val s = max(W / iw, H / ih) * breathe
    val dw = iw * s
    val dh = ih * s
    val ox = (W - dw) / 2f
    val oy = (H - dh) / 2f
    fun X(u: Float) = ox + u * dw
    fun Y(v: Float) = oy + v * dh

    drawImage(
        img,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(img.width, img.height),
        dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()),
        dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
        filterQuality = FilterQuality.Medium,
    )

    // الورد بيتمايل مع الهوا — في الأطراف بس، بعيد عن العربية
    val regions = listOf(
        floatArrayOf(0f, 0.36f, 0.27f, 1f),
        floatArrayOf(0.87f, 0.62f, 1f, 1f),
        floatArrayOf(0.27f, 0.91f, 0.87f, 1f),
    )
    val strip = max(2f, (H / 120f).roundToInt().toFloat())
    val gw = sin(t * 0.6f)
    val gust = 0.45f + 0.55f * gw * gw
    for (r in regions) {
        val u0 = r[0]; val v0 = r[1]; val u1 = r[2]; val v1 = r[3]
        val y0 = Y(v0)
        val y1 = min(Y(v1), H)
        val srcX = (u0 * iw).toInt()
        val srcW = ((u1 - u0) * iw).toInt().coerceAtLeast(1)
        val dstW = ((u1 - u0) * dw).roundToInt().coerceAtLeast(1)
        var y = y0
        while (y < y1) {
            val depth = (y - y0) / max(1f, y1 - y0)
            val dx = (sin(t * 2.0f + y * 0.05f) * (1.4f + 2.6f * (1f - depth)) - 1.2f * gust) * gust * (H / 240f)
            val srcY = ((y - oy) / s).toInt().coerceIn(0, img.height - 1)
            val srcH = max(1, (strip / s).roundToInt()).coerceAtMost(img.height - srcY)
            drawImage(
                img,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset((X(u0) + dx).roundToInt(), y.roundToInt()),
                dstSize = IntSize(dstW, strip.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
            y += strip
        }
    }

    // كور نور فاتحة بالنهار، ماشية مع الهوا
    if (!dark) {
        drawRect(
            Brush.radialGradient(
                listOf(Color(1f, 0.98f, 0.92f, 0.35f), Color(1f, 0.98f, 0.92f, 0f)),
                center = Offset(W * 0.92f, -H * 0.1f),
                radius = W * 0.6f,
            ),
            size = Size(W, H),
        )
        for (i in 0 until 9) {
            val per = 1.4f
            val u = wrap(rnd(i + 400) * per - t * 0.012f * (0.5f + rnd(i + 410)), per) - 0.2f
            val v = 0.08f + rnd(i + 420) * 0.75f + sin(t * 0.5f + i) * 0.015f
            val rad = H * (0.05f + rnd(i + 430) * 0.10f)
            val a = 0.10f + 0.10f * (0.5f + 0.5f * sin(t * 0.7f + i * 1.7f))
            val c = Offset(W * u, H * v)
            drawCircle(
                Brush.radialGradient(
                    0.0f to Color(1f, 1f, 0.98f, a * 0.9f),
                    0.75f to Color(1f, 1f, 0.98f, a),
                    1.0f to Color(1f, 1f, 0.98f, 0f),
                    center = c,
                    radius = rad,
                ),
                radius = rad,
                center = c,
            )
            drawCircle(Color(1f, 1f, 1f, (a * 1.2f).coerceAtMost(1f)), rad * 0.92f, c, style = Stroke(1f))
        }
    }

    // بتلات وردي طايرة مع الريح
    for (i in 0 until 12) {
        val px = wrap(rnd(i + 100) * 1.3f - t * 0.06f * (0.6f + rnd(i + 110)) + sin(t * 0.9f + i) * 0.01f, 1.3f) - 0.15f
        val py = wrap(rnd(i + 120) + t * 0.035f * (0.6f + rnd(i + 130)), 1.05f) - 0.03f
        val a = H * 0.014f
        val b = H * 0.008f
        withTransform({
            translate(W * px, H * py)
            rotate((t * 1.4f + i) * 57.2958f, pivot = Offset.Zero)
        }) {
            drawOval(
                if (dark) Color(1f, 0.47f, 0.7f, 0.75f) else Color(0.957f, 0.47f, 0.627f, 0.85f),
                topLeft = Offset(-a, -b),
                size = Size(a * 2, b * 2),
            )
        }
    }

    if (dark) {
        // نجوم صغيرة بتلمع
        for (i in 0 until 26) {
            val u = rnd(i + 200)
            val v = rnd(i + 210) * 0.38f
            if (u > 0.70f && u < 0.86f && v < 0.27f) continue
            val a = max(0f, sin(t * (1.2f + rnd(i + 220)) + i * 2.1f))
            if (a <= 0.01f) continue
            val r = H * (0.0025f + rnd(i + 230) * 0.0025f) * a
            val cx = X(u)
            val cy = Y(v)
            val star = Path().apply {
                moveTo(cx, cy - r * 2.2f); lineTo(cx + r * 0.5f, cy); lineTo(cx, cy + r * 2.2f); lineTo(cx - r * 0.5f, cy); close()
                moveTo(cx - r * 2.2f, cy); lineTo(cx, cy + r * 0.5f); lineTo(cx + r * 2.2f, cy); lineTo(cx, cy - r * 0.5f); close()
            }
            drawPath(star, Color(1f, 1f, 1f, 0.9f * a))
        }
        // نور القمر بينبض بالراحة
        val mc = Offset(X(0.785f), Y(0.155f))
        val pulse = 0.5f + 0.5f * sin(t * 0.8f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(1f, 0.94f, 0.78f, 0.18f + 0.10f * pulse), Color(1f, 0.94f, 0.78f, 0f)),
                center = mc,
                radius = dw * (0.10f + 0.02f * pulse),
            ),
            radius = dw * 0.14f,
            center = mc,
        )
    }
}
