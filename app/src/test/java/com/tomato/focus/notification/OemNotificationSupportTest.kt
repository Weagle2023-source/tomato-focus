package com.tomato.focus.notification

import com.tomato.focus.domain.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OemNotificationSupportTest {
    @Test
    fun recognizesSupportedManufacturerFamilies() {
        assertEquals(DeviceFamily.VIVO, OemNotificationSupport.deviceFamily("vivo", "iQOO"))
        assertEquals(DeviceFamily.VIVO, OemNotificationSupport.deviceFamily("iQOO", "iQOO"))
        assertEquals(DeviceFamily.OPPO, OemNotificationSupport.deviceFamily("OPPO", "OPPO"))
        assertEquals(DeviceFamily.OPPO, OemNotificationSupport.deviceFamily("OnePlus", "OnePlus"))
        assertEquals(DeviceFamily.OPPO, OemNotificationSupport.deviceFamily("realme", "realme"))
        assertEquals(DeviceFamily.OTHER, OemNotificationSupport.deviceFamily("Xiaomi", "Redmi"))
    }

    @Test
    fun superXOnlyReplacesStandardPromotionForVivoCountdownOnAndroid16() {
        assertTrue(vivoSuperX(TimerMode.COUNTDOWN, running = true, targetSeconds = 1_500))
        assertFalse(vivoSuperX(TimerMode.STOPWATCH, running = true, targetSeconds = 0))
        assertFalse(vivoSuperX(TimerMode.COUNTDOWN, running = false, targetSeconds = 1_500))
        assertFalse(vivoSuperX(TimerMode.COUNTDOWN, running = true, targetSeconds = 0))
        assertFalse(
            OemNotificationSupport.usesVivoSuperX(
                DeviceFamily.VIVO,
                sdkInt = 35,
                mode = TimerMode.COUNTDOWN,
                running = true,
                targetSeconds = 1_500,
            ),
        )
        assertFalse(
            OemNotificationSupport.usesVivoSuperX(
                DeviceFamily.OPPO,
                sdkInt = 36,
                mode = TimerMode.COUNTDOWN,
                running = true,
                targetSeconds = 1_500,
            ),
        )
    }

    @Test
    fun standardPromotionAppliesToOppoAndCountsAsVivoStopwatchFallback() {
        assertTrue(standardPromotion(DeviceFamily.OPPO, TimerMode.COUNTDOWN, running = true))
        assertTrue(standardPromotion(DeviceFamily.OPPO, TimerMode.STOPWATCH, running = true))
        assertTrue(standardPromotion(DeviceFamily.VIVO, TimerMode.STOPWATCH, running = true))
        assertFalse(standardPromotion(DeviceFamily.VIVO, TimerMode.COUNTDOWN, running = true))
        assertFalse(standardPromotion(DeviceFamily.OPPO, TimerMode.COUNTDOWN, running = false))
        assertFalse(
            OemNotificationSupport.requestsStandardPromotion(
                DeviceFamily.OPPO,
                sdkInt = 35,
                mode = TimerMode.COUNTDOWN,
                running = true,
                targetSeconds = 1_500,
            ),
        )
    }

    @Test
    fun permissionHintOnlyAppearsForStandardPromotionWithoutAccess() {
        assertTrue(offerSettings(DeviceFamily.OPPO, TimerMode.COUNTDOWN, canPostPromoted = false))
        assertTrue(offerSettings(DeviceFamily.OTHER, TimerMode.STOPWATCH, canPostPromoted = false))
        assertTrue(offerSettings(DeviceFamily.VIVO, TimerMode.STOPWATCH, canPostPromoted = false))
        assertFalse(offerSettings(DeviceFamily.VIVO, TimerMode.COUNTDOWN, canPostPromoted = false))
        assertFalse(offerSettings(DeviceFamily.OPPO, TimerMode.COUNTDOWN, canPostPromoted = true))
        assertFalse(
            OemNotificationSupport.offersStandardPromotionSettings(
                DeviceFamily.OPPO,
                sdkInt = 35,
                mode = TimerMode.COUNTDOWN,
                targetSeconds = 1_500,
                canPostPromoted = false,
            ),
        )
    }

    @Test
    fun superXCountdownUsesSystemElapsedRealtimeDeadline() {
        assertEquals(
            "{\"base\":1700000000123,\"countDown\":true,\"started\":true," +
                "\"elapsedFormatS\":\"%1\$d\",\"elapsedFormatMS\":\"%1\$02d:%2\$02d\"," +
                "\"elapsedFormatHMS\":\"%1\$02d:%2\$02d:%3\$02d\",\"minUnit\":\"M\"," +
                "\"contentFormat\":\"%s\"}",
            VivoSuperX.countdownJson(1_700_000_000_123L),
        )
    }

    private fun vivoSuperX(mode: TimerMode, running: Boolean, targetSeconds: Int): Boolean =
        OemNotificationSupport.usesVivoSuperX(DeviceFamily.VIVO, 36, mode, running, targetSeconds)

    private fun standardPromotion(family: DeviceFamily, mode: TimerMode, running: Boolean): Boolean =
        OemNotificationSupport.requestsStandardPromotion(family, 36, mode, running, 1_500)

    private fun offerSettings(family: DeviceFamily, mode: TimerMode, canPostPromoted: Boolean): Boolean =
        OemNotificationSupport.offersStandardPromotionSettings(
            family,
            sdkInt = 36,
            mode = mode,
            targetSeconds = 1_500,
            canPostPromoted = canPostPromoted,
        )
}
