package com.noor.tasbih

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * العداد شغال طول الوقت من هنا: الدايرة + زراير الدركسيون.
 * بيبدأ لوحده لما العربية تدور، ولما الشاشة الوردية تفتح.
 */
class TasbihFgService : Service() {

    override fun onCreate() {
        super.onCreate()
        Tasbih.init(this)
        goForeground()
        if (core == null) {
            core = TasbihCore(this).also { it.start() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        when (intent?.action) {
            "com.noor.tasbih.PAUSE_KEYS" -> {
                core?.keysPaused = true
                // أمان: لو الشاشة الوردية مرجعتش، نرجّع الزراير بعد دقيقتين
                android.os.Handler(mainLooper).postDelayed({ core?.keysPaused = false }, 120_000L)
            }
            "com.noor.tasbih.RESUME_KEYS" -> core?.keysPaused = false
        }
        core?.refresh()
        return START_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(NotificationChannel(CH, "عداد التسبيح", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("عداد التسبيح شغال")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(1, n)
        } catch (e: Exception) {}
    }

    override fun onDestroy() {
        core?.stop()
        core = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CH = "tasbih"
        var core: TasbihCore? = null
            private set

        fun start(ctx: Context) {
            try {
                ctx.startForegroundService(Intent(ctx, TasbihFgService::class.java))
            } catch (e: Exception) {}
        }
    }
}

/** بيشغّل العداد لما العربية تدور أو التطبيق يتحدّث. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TasbihFgService.start(context)
    }
}
