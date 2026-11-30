package com.noor.pinklauncher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Build
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

@Composable
private fun HeaderButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    PinkButton(Modifier.height(64.dp).padding(0.dp), onClick = onClick) {
        Spacer(Modifier.width(24.dp))
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        T(label, 22.sp, weight = 600, color = Color.White)
        Spacer(Modifier.width(26.dp))
    }
}

@Composable
private fun GhostButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .border(1.dp, p.line, RoundedCornerShape(32.dp))
            .clickable { onClick() }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        T(label, 19.sp, weight = 500, color = p.accentText)
    }
}

// ---------------- كل التطبيقات ----------------
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val apps = remember { AppActions.allApps(ctx) }
    var showLog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HeaderButton("رجوع", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
            T("كل التطبيقات", 34.sp, weight = 300, modifier = Modifier.weight(1f))
            val prefs = remember { ctx.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
            var autoZ by remember { mutableStateOf(prefs.getBoolean("auto_zlink", true)) }
            GhostButton(if (autoZ) "CarPlay تلقائي: شغّال" else "CarPlay تلقائي: مقفول", Icons.Outlined.PhoneIphone) {
                autoZ = !autoZ
                prefs.edit().putBoolean("auto_zlink", autoZ).apply()
            }
            var autoD by remember { mutableStateOf(prefs.getBoolean("auto_dua", true)) }
            GhostButton(if (autoD) "الأدعية: شغّالة" else "الأدعية: مقفولة", Icons.AutoMirrored.Outlined.VolumeUp) {
                autoD = !autoD
                prefs.edit().putBoolean("auto_dua", autoD).apply()
            }
            GhostButton("الرئيسية", Icons.Outlined.Home) { AppActions.homeSettings(ctx) }
            GhostButton(if (showLog) "التطبيقات" else "السجل", Icons.Outlined.Info) { showLog = !showLog }
        }
        if (showLog) {
            LogPanel(Modifier.weight(1f).fillMaxWidth())
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.weight(1f).fillMaxWidth().glass(p),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(apps, key = { it.pkg }) { app ->
                val bmp = remember(app.pkg) {
                    try { app.icon?.toBitmap(128, 128)?.asImageBitmap() } catch (e: Exception) { null }
                }
                Column(
                    Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { AppActions.openPkg(ctx, app.pkg) }
                        .padding(vertical = 14.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (bmp != null) Image(bmp, contentDescription = null, modifier = Modifier.size(64.dp))
                    else Box(Modifier.size(64.dp).clip(CircleShape).background(p.soft))
                    Spacer(Modifier.height(8.dp))
                    T(app.label, 16.sp, weight = 500, maxLines = 1)
                }
            }
        }
    }
}

// ---------------- تعديل الخطوات ----------------
@Composable
fun EditStepsScreen(
    startSteps: List<String>,
    stopSteps: List<String>,
    onChange: (which: Int, steps: List<String>) -> Unit,
    onBack: () -> Unit,
) {
    val p = LocalPal.current
    val fonts = LocalFonts.current
    var which by remember { mutableStateOf(0) }
    var draft by remember { mutableStateOf("") }
    val list = if (which == 0) startSteps else stopSteps

    fun update(block: (MutableList<String>) -> Unit) {
        val copy = list.toMutableList()
        block(copy)
        onChange(which, copy)
    }

    fun add() {
        val v = draft.trim()
        if (v.isNotEmpty()) {
            update { it.add(v) }
            draft = ""
        }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HeaderButton("حفظ ورجوع", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
            T("تعديل الخطوات", 34.sp, weight = 300, modifier = Modifier.weight(1f))
            GhostButton("الخطوات الأصلية", Icons.Rounded.Restore) {
                onChange(which, if (which == 0) StepsStore.defaultStart else StepsStore.defaultStop)
            }
            Row(
                Modifier.clip(RoundedCornerShape(18.dp)).background(p.soft).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("قبل ما أتحرك", "لما أوقف").forEachIndexed { i, label ->
                    val on = i == which
                    Box(
                        Modifier
                            .width(180.dp)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) p.glass else Color.Transparent)
                            .clickable { which = i },
                        contentAlignment = Alignment.Center,
                    ) {
                        T(label, 20.sp, weight = if (on) 700 else 500, color = if (on) p.accentText else p.muted)
                    }
                }
            }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().glass(p),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(list) { i, text ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.bg)
                        .padding(start = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(p.soft), contentAlignment = Alignment.Center) {
                        T(toArabicDigits(i + 1), 20.sp, weight = 700, color = p.accentText)
                    }
                    T(text, 22.sp, weight = 500, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                    RowIcon(Icons.Rounded.KeyboardArrowUp, "طلّعي الخطوة لفوق", p.muted, enabled = i > 0) {
                        update { l -> val t = l[i - 1]; l[i - 1] = l[i]; l[i] = t }
                    }
                    RowIcon(Icons.Rounded.KeyboardArrowDown, "نزّلي الخطوة لتحت", p.muted, enabled = i < list.size - 1) {
                        update { l -> val t = l[i + 1]; l[i + 1] = l[i]; l[i] = t }
                    }
                    RowIcon(Icons.Outlined.Delete, "امسحي الخطوة", p.accentText, enabled = true) {
                        update { l -> l.removeAt(i) }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .height(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.glass)
                    .border(2.dp, p.soft, RoundedCornerShape(20.dp))
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) T("اكتبي خطوة جديدة…", 22.sp, color = p.muted)
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = fonts.w(400), fontSize = 22.sp, color = p.ink),
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PinkButton(Modifier.width(220.dp).height(72.dp), onClick = { add() }) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                T("إضافة", 24.sp, weight = 600, color = Color.White)
            }
        }
    }
}

@Composable
private fun RowIcon(icon: ImageVector, desc: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = if (enabled) tint else tint.copy(alpha = 0.3f), modifier = Modifier.size(26.dp))
    }
}


// ---------------- سجل التشغيل ----------------
@Composable
private fun LogPanel(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val v = DiagLog.version.intValue
    val lines = remember(v) { DiagLog.all() }
    Column(modifier.glass(p).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            T("سجل التشغيل (الأحدث فوق)", 22.sp, weight = 600, modifier = Modifier.weight(1f))
            GhostButton("مسح", Icons.Outlined.Delete) { DiagLog.clear() }
            GhostButton("حول الجهاز", Icons.Outlined.Info) {
                try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {}
            }
            GhostButton("خيارات المطور", Icons.Outlined.Build) {
                try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {}
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(lines) { line -> T(line, 16.sp, color = p.ink, maxLines = 2) }
        }
    }
}
