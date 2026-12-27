package com.tomato.focus.notification

import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.Parcelable
import android.os.SystemClock

internal object VivoSuperX {
    private const val PREFIX = "notification.superx"
    private const val BASE = "$PREFIX.baseInfos"

    fun countdownJson(deadlineElapsedRealtimeMs: Long): String =
        "{\"base\":$deadlineElapsedRealtimeMs,\"countDown\":true,\"started\":true," +
            "\"elapsedFormatS\":\"%1\$d\",\"elapsedFormatMS\":\"%1\$02d:%2\$02d\"," +
            "\"elapsedFormatHMS\":\"%1\$02d:%2\$02d:%3\$02d\",\"minUnit\":\"M\"," +
            "\"contentFormat\":\"%s\"}"

    fun extras(
        context: Context,
        remainingMs: Long,
        label: String,
        iconRes: Int,
        click: PendingIntent,
        elapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
    ): Bundle {
        val countdown = countdownJson(elapsedRealtimeMs + remainingMs.coerceAtLeast(0L))
        val image = Icon.createWithResource(context, iconRes)
        val baseInfos = Bundle().apply {
            putParcelable("$BASE.icon", image)
            putString("$BASE.title", countdown)
            putString("$BASE.content", label)
            putInt("$BASE.subInfo", 4)
            putParcelableArrayList("$BASE.subImageList", ArrayList<Parcelable>())
            putParcelableArrayList("$BASE.subInfoClickRespList", ArrayList<Parcelable>())
        }
        return Bundle().apply {
            putInt("$PREFIX.operation", 0)
            putInt("$PREFIX.template", 4)
            putBoolean("$PREFIX.showNotify", true)
            putBoolean("$PREFIX.islandNotify", false)
            putBoolean("$PREFIX.sound", false)
            putString("$PREFIX.scene", "TIMER")
            putInt("$PREFIX.displays", 273)
            putParcelable("$PREFIX.clickResp", click)
            putBundle(BASE, baseInfos)
            putBundle("$PREFIX.capsule", Bundle().apply {
                putInt("$PREFIX.capsule.state", 1)
                putParcelable("$PREFIX.capsule.icon", image)
                putString("$PREFIX.capsule.content", countdown)
                putInt("$PREFIX.capsule.showTime", -1)
            })
            putBundle("$PREFIX.shortInfos", Bundle().apply {
                putParcelable("$PREFIX.shortInfos.image", image)
                putParcelable("$PREFIX.shortInfos.OriginBImage", image)
                putString("$PREFIX.shortInfos.coreInfoShort", countdown)
                putString("$PREFIX.shortInfos.describeShort", label)
            })
            putBundle("$PREFIX.island", Bundle().apply {
                putInt("island.superx.leftTemplate", 1)
                putInt("island.superx.rightTemplate", 4)
                putInt("island.superx.showTime", -1)
                putString("island.superx.landingInfo", "{ mType: \"app\", mPkgName: \"${context.packageName}\"}")
                putBundle("island.superx.leftInfo", Bundle().apply {
                    putParcelable("island.superx.leftInfo.icon", image)
                })
                putBundle("island.superx.rightInfo", Bundle().apply {
                    putString("island.superx.rightInfo.content", countdown)
                })
                putBundle("island.superx.baseInfos", baseInfos)
            })
        }
    }
}
