package com.tomato.focus.notification

import com.tomato.focus.domain.TimerMode
import java.util.Locale

enum class DeviceFamily {
    VIVO,
    OPPO,
    OTHER,
}

object OemNotificationSupport {
    fun deviceFamily(manufacturer: String?, brand: String?): DeviceFamily {
        val identity = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase(Locale.ROOT)
        return when {
            identity.contains("vivo") || identity.contains("iqoo") -> DeviceFamily.VIVO
            identity.contains("oppo") || identity.contains("oneplus") ||
                identity.contains("realme") -> DeviceFamily.OPPO
            else -> DeviceFamily.OTHER
        }
    }

    fun usesVivoSuperX(
        family: DeviceFamily,
        sdkInt: Int,
        mode: TimerMode,
        running: Boolean,
        targetSeconds: Int,
    ): Boolean = family == DeviceFamily.VIVO && sdkInt >= 36 && mode == TimerMode.COUNTDOWN &&
        running && targetSeconds > 0

    fun requestsStandardPromotion(
        family: DeviceFamily,
        sdkInt: Int,
        mode: TimerMode,
        running: Boolean,
        targetSeconds: Int,
    ): Boolean = sdkInt >= 36 && running &&
        !usesVivoSuperX(family, sdkInt, mode, running, targetSeconds)

    fun offersStandardPromotionSettings(
        family: DeviceFamily,
        sdkInt: Int,
        mode: TimerMode,
        targetSeconds: Int,
        canPostPromoted: Boolean,
    ): Boolean = sdkInt >= 36 && !canPostPromoted &&
        !usesVivoSuperX(family, sdkInt, mode, running = true, targetSeconds = targetSeconds)
}
