package com.noor.tasbih

import android.service.notification.NotificationListenerService

/**
 * مش بنقرأ أي إشعار. الإذن ده بس بيخلينا نعرف مين بيشغّل صوت دلوقتي (يوتيوب، CarPlay...)
 * عشان الضغطة المطولة تبعتله سكيب أو رجوع.
 */
class TasbihNotifListener : NotificationListenerService()
