package com.noor.tasbih

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * اختياري: لو اتفعّل من "تسهيل الاستخدام"، بيوصّل للعداد أي زرار بيوصل كزرار عادي.
 * العداد نفسه شغال من غيره (من خدمة TasbihFgService).
 */
class TasbihService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        TasbihFgService.start(this)
    }

    override fun onKeyEvent(e: KeyEvent): Boolean = TasbihFgService.core?.onKeyEvent(e) ?: false
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
