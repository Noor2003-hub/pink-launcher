package com.noor.pinklauncher

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.min
import kotlin.math.roundToInt

enum class Screen { Home, Apps, Edit }

class MainActivity : ComponentActivity() {

    // الحالة اللي بيشوفها الـ Compose
    private var carLoc by mutableStateOf<CarLocation?>(null)
    private var trip by mutableStateOf(TripInfo())
    private var lastTripLoc: Location? = null
    private var lastMoveAt = 0L
    private var screen by mutableStateOf(Screen.Home)
    private var freshStart by mutableIntStateOf(0)
    private var pausedAt = 0L

    private val locationManager by lazy { getSystemService(LOCATION_SERVICE) as LocationManager }

    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) = onLocation(l)
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    // أول ما الموبايل يتوصل بالبلوتوث، نفتح ZLink مرة واحدة
    // أول ما الموبايل يتوصل فعلًا (بلوتوث أو وصلة USB)، نفتح ZLink مرة واحدة
    private var lastZlinkAuto = 0L
    private val phoneReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val isPhone = when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    // نتجاهل أي جهاز بلوتوث مش موبايل (زي قطعة فحص العربية)
                    try {
                        @Suppress("DEPRECATION")
                        val dev: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        val cls = dev?.bluetoothClass?.majorDeviceClass
                        cls == null || cls == android.bluetooth.BluetoothClass.Device.Major.PHONE
                    } catch (e: SecurityException) {
                        true
                    }
                }
                android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    // الآيفون رقم الشركة بتاعه في الـ USB هو 0x05AC
                    @Suppress("DEPRECATION")
                    val dev: android.hardware.usb.UsbDevice? = intent.getParcelableExtra(android.hardware.usb.UsbManager.EXTRA_DEVICE)
                    dev == null || dev.vendorId == 0x05AC
                }
                else -> false
            }
            if (!isPhone) return
            if (!getSharedPreferences("settings", MODE_PRIVATE).getBoolean("auto_zlink", true)) return
            val nowT = SystemClock.elapsedRealtime()
            if (lastZlinkAuto != 0L && nowT - lastZlinkAuto < 3 * 60 * 1000L) return
            lastZlinkAuto = nowT
            // نستنى ثانيتين عشان الاتصال يكمل
            Handler(Looper.getMainLooper()).postDelayed({ AppActions.carPlay(this@MainActivity, quiet = true) }, 2000L)
        }
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startLocation() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val needed = mutableListOf<String>()
        if (!hasLocationPermission()) {
            needed += Manifest.permission.ACCESS_FINE_LOCATION
            needed += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())

        ContextCompat.registerReceiver(
            this,
            phoneReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )

        setContent { LauncherRoot() }
    }


    override fun onDestroy() {
        try { unregisterReceiver(phoneReceiver) } catch (e: Exception) {}
        try { locationManager.removeUpdates(listener) } catch (e: Exception) {}
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // زرار Home يرجّع للشاشة الرئيسية
        screen = Screen.Home
    }

    override fun onResume() {
        super.onResume()
        startLocation()
        // لو الشاشة كانت مقفولة أكتر من 10 دقايق، غالبًا إنتِ لسه راكبة: ابدئي من دعاء الركوب
        val longPause = pausedAt != 0L && SystemClock.elapsedRealtime() - pausedAt > 10 * 60 * 1000L
        if (longPause) {
            freshStart++
            screen = Screen.Home
        }
    }

    override fun onPause() {
        super.onPause()
        pausedAt = SystemClock.elapsedRealtime()
        // بنسيب الموقع شغال عشان المشوار يتحسب حتى وإنتِ فاتحة CarPlay
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun startLocation() {
        if (!hasLocationPermission()) return
        try {
            for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                if (locationManager.allProviders.contains(provider)) {
                    locationManager.getLastKnownLocation(provider)?.let { if (carLoc == null) onLocation(it) }
                    locationManager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
                }
            }
        } catch (e: SecurityException) {
        } catch (e: IllegalArgumentException) {
        }
    }

    private fun onLocation(l: Location) {
        val kmh = if (l.hasSpeed()) (l.speed * 3.6f).roundToInt() else 0
        val bearing = if (l.hasBearing() && kmh > 3) l.bearing else (carLoc?.bearing ?: 0f)
        carLoc = CarLocation(l.latitude, l.longitude, bearing, kmh)

        // حساب المشوار: يبدأ لما العربية تتحرك، ويبدأ من جديد لو وقفتي أكتر من ١٠ دقايق
        val now = System.currentTimeMillis()
        if (kmh >= 5 && (l.provider == LocationManager.GPS_PROVIDER || !l.hasAccuracy() || l.accuracy < 50f)) {
            if (!trip.active || now - lastMoveAt > 10 * 60 * 1000L) {
                trip = TripInfo(startMillis = now, distanceM = 0f, active = true)
            } else {
                lastTripLoc?.let { prev ->
                    val d = prev.distanceTo(l)
                    if (d < 1000f) trip = trip.copy(distanceM = trip.distanceM + d)
                }
            }
            lastTripLoc = l
            lastMoveAt = now
        }
    }

    @Composable
    private fun LauncherRoot() {
        val ctx = LocalContext.current
        val fonts = remember { Fonts(ctx) }

        var now by remember { mutableStateOf(Calendar.getInstance()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = Calendar.getInstance()
                delay(5_000)
            }
        }
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val pal = if (hour >= 18 || hour < 6) DarkPal else LightPal

        // الطقس: آخر قراءة محفوظة، وبعدين تحديث كل نص ساعة
        var weather by remember { mutableStateOf(WeatherRepo.cached(ctx)) }
        val locNow by rememberUpdatedState(carLoc)
        LaunchedEffect(Unit) {
            while (true) {
                val l = locNow
                WeatherRepo.fetch(ctx, l?.lat ?: 29.3759, l?.lon ?: 47.9774)?.let { weather = it }
                delay(if (weather == null) 60_000L else 30 * 60_000L)
            }
        }

        // الخطوات
        var startSteps by remember { mutableStateOf(StepsStore.load(ctx, 0)) }
        var stopSteps by remember { mutableStateOf(StepsStore.load(ctx, 1)) }
        var mode by remember { mutableIntStateOf(0) }
        var idx0 by remember { mutableIntStateOf(0) }
        var idx1 by remember { mutableIntStateOf(0) }
        LaunchedEffect(freshStart) {
            if (freshStart > 0) { mode = 0; idx0 = 0; idx1 = 0 }
        }

        BackHandler(enabled = true) { screen = Screen.Home }

        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalFonts provides fonts,
            LocalPal provides pal,
        ) {
            Box(Modifier.fillMaxSize()) {
                SilkBackground(Modifier.fillMaxSize())
                // التصميم معمول على 1280×720، وبيتكبّر أو يتصغّر على حسب الشاشة
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }
                    val hPx = with(density) { maxHeight.toPx() }
                    val scale = min(wPx / 1280f, hPx / 720f)
                    CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
                        Box(Modifier.requiredSize(1280.dp, 720.dp)) {
                            when (screen) {
                                Screen.Home -> HomeScreen(
                                    now = now,
                                    weather = weather,
                                    loc = carLoc,
                                    trip = trip,
                                    mode = mode,
                                    idx = if (mode == 0) idx0 else idx1,
                                    steps = if (mode == 0) startSteps else stopSteps,
                                    onMode = { mode = it },
                                    onIdx = { v ->
                                        val total = if (mode == 0) startSteps.size + 1 else stopSteps.size
                                        val c = v.coerceIn(0, total)
                                        if (mode == 0) idx0 = c else idx1 = c
                                    },
                                    onEdit = { screen = Screen.Edit },
                                    onApps = { screen = Screen.Apps },
                                )
                                Screen.Apps -> AppsScreen(onBack = { screen = Screen.Home })
                                Screen.Edit -> EditStepsScreen(
                                    startSteps = startSteps,
                                    stopSteps = stopSteps,
                                    onChange = { which, list ->
                                        StepsStore.save(ctx, which, list)
                                        if (which == 0) { startSteps = list; idx0 = 0 } else { stopSteps = list; idx1 = 0 }
                                    },
                                    onBack = { screen = Screen.Home },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
