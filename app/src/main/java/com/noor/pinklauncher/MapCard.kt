package com.noor.pinklauncher

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapCard(dark: Boolean, loc: CarLocation?, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val web = remember { mutableStateOf<WebView?>(null) }
    val loaded = remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier
            .shadow(16.dp, shape, ambientColor = p.shadow, spotColor = p.shadow)
            .clip(shape)
            .background(p.bg)
            .border(4.dp, p.rim, shape)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(28.dp)),
            factory = { c ->
                val loader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(c))
                    .build()
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            loader.shouldInterceptRequest(request.url)

                        override fun onPageFinished(view: WebView, url: String) {
                            loaded.value = true
                        }
                    }
                    loadUrl("https://appassets.androidplatform.net/assets/map/index.html")
                    web.value = this
                }
            },
        )

        // الضغط على الخريطة يفتح تطبيق الخرائط
        Box(
            Modifier
                .matchParentSize()
                .clickable { AppActions.maps(ctx) }
        )

        // عداد السرعة
        SpeedGauge(loc?.kmh ?: 0, Modifier.align(Alignment.TopStart).padding(18.dp))

        // مواقيت الصلاة
        PrayerPanel(loc, Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth())
    }

    LaunchedEffect(dark, loaded.value) {
        if (loaded.value) web.value?.evaluateJavascript("setTheme($dark)", null)
    }
    LaunchedEffect(loc, loaded.value) {
        val l = loc ?: return@LaunchedEffect
        if (loaded.value) web.value?.evaluateJavascript("setPos(${l.lat},${l.lon},${l.bearing},${l.kmh})", null)
    }
}

@Composable
private fun SpeedGauge(kmh: Int, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val fraction = (kmh / 140f).coerceIn(0f, 1f)
    Box(
        modifier
            .size(104.dp)
            .shadow(12.dp, CircleShape, ambientColor = p.shadow, spotColor = p.shadow)
            .clip(CircleShape)
            .background(if (p.dark) DarkPal.glass else LightPal.glass)
            .drawBehind {
                val stroke = 3.dp.toPx()
                val inset = 7.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(p.goldLine, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                if (fraction > 0f) {
                    drawArc(p.accent, 135f, 270f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke + 1f, cap = StrokeCap.Round))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            T("$kmh", 38.sp, weight = 400, tight = true)
            T("كم/س", 14.sp, color = p.muted)
        }
    }
}
